package tn.enetcom.gestionabsences.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import tn.enetcom.gestionabsences.dto.DecisionDto;
import tn.enetcom.gestionabsences.dto.DemandeAValiderDto;
import tn.enetcom.gestionabsences.dto.MaDemandeDto;
import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;
import tn.enetcom.gestionabsences.entity.enums.Role;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.entity.enums.TypeAction;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.repository.ValidationRepository;
import tn.enetcom.gestionabsences.service.exception.AccesInterditException;
import tn.enetcom.gestionabsences.service.exception.RegleMetierException;
import tn.enetcom.gestionabsences.service.exception.RessourceIntrouvableException;
import tn.enetcom.gestionabsences.service.journal.JournalService;
import tn.enetcom.gestionabsences.service.notification.NotificationService;

/**
 * Validation des demandes.
 * - Manager : demandes en attente des employés de son équipe. Il ne peut pas valider sa propre demande.
 * - RH : demandes en attente des managers (celles que leur manager ne peut pas valider lui-même).
 *
 * Après chaque décision (approbation ou refus), un mail part vers l'employé (NotificationService)
 * et une ligne est écrite dans le journal des actions (JournalService), une fois la base à jour.
 */
@Service
@Transactional
public class ValidationService {

    private static final Logger LOG = LoggerFactory.getLogger(ValidationService.class);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH);

    private final ValidationRepository demandeRepository;
    private final EmployeRepository employeRepository;
    private final NotificationService notifications;
    private final JournalService journal;
    private final RegleValidationService regles;

    public ValidationService(ValidationRepository demandeRepository, EmployeRepository employeRepository,
            NotificationService notifications, JournalService journal, RegleValidationService regles) {
        this.demandeRepository = demandeRepository;
        this.employeRepository = employeRepository;
        this.notifications = notifications;
        this.journal = journal;
        this.regles = regles;
    }

    /* ------------------------------------------------------------ Manager */

    /** Demandes en attente de l'équipe du manager connecté (identifié par l'e-mail de son compte). */
    @Transactional(readOnly = true)
    public List<DemandeAValiderDto> demandesEnAttente(String emailManager) {
        Employe manager = manager(emailManager);
        return demandeRepository
                .findByStatutAndEmployeEquipeIdOrderByDateDebutAscIdAsc(StatutDemande.EN_ATTENTE, manager.getEquipe().getId())
                .stream()
                .map(d -> versDto(d, e -> e.getId().equals(manager.getId())))
                .toList();
    }

    /** Demandes du manager connecté, avec la décision des RH (motif en cas de refus). */
    @Transactional(readOnly = true)
    public List<MaDemandeDto> mesDemandes(String emailManager) {
        Employe manager = manager(emailManager);
        return demandeRepository.findByEmployeIdOrderByDateCreationDescIdDesc(manager.getId()).stream()
                .map(d -> new MaDemandeDto(d.getId(), d.getReference(), d.getType().name(), d.getDateDebut(),
                        d.getDateFin(), d.getDuree(), d.getStatut().name(), d.getDateCreation(), d.getDateDecision(),
                        d.getCommentaireDecision()))
                .toList();
    }

    /** confirmation : le manager accepte que l'équipe passe sous son effectif minimal (RG-09, scénario 3). */
    public DecisionDto approuver(Long id, String emailManager, boolean confirmation) {
        return approuver(demandeDuManager(id, manager(emailManager)), confirmation);
    }

    public DecisionDto refuser(Long id, String motif, String emailManager) {
        return refuser(demandeDuManager(id, manager(emailManager)), motif);
    }

    /** Vérifie que le manager a le droit de décider de cette demande. */
    private Demande demandeDuManager(Long id, Employe manager) {
        Demande demande = charger(id);
        Employe demandeur = demande.getEmploye();
        // Règle : un manager ne valide jamais sa propre demande.
        if (demandeur.getId().equals(manager.getId())) {
            throw new AccesInterditException(
                    "Vous ne pouvez pas valider votre propre demande : elle est traitée par les RH.");
        }
        if (!demandeur.getEquipe().getId().equals(manager.getEquipe().getId())) {
            throw new AccesInterditException("Cette demande ne concerne pas un employé de votre équipe.");
        }
        return demande;
    }

    private Employe manager(String email) {
        return employeRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new AccesInterditException("Aucun employé n'est associé au compte " + email
                        + " : impossible de déterminer votre équipe."));
    }

    /* ------------------------------------------------------------ RH */

    /** Demandes en attente des managers, validées par les RH. */
    @Transactional(readOnly = true)
    public List<DemandeAValiderDto> demandesDesManagersEnAttente() {
        List<String> emailsManagers = demandeRepository.emailsDesComptes(Role.MANAGER);
        if (emailsManagers.isEmpty()) {
            return List.of();
        }
        return demandeRepository.demandesDesEmails(StatutDemande.EN_ATTENTE, emailsManagers).stream()
                .map(d -> versDto(d, e -> false))
                .toList();
    }

    /** Approbation par les RH : le manager la voit dans « Mes demandes ». */
    public DecisionDto approuverParRh(Long id, boolean confirmation) {
        return approuver(demandeDUnManager(id), confirmation);
    }

    /** Refus par les RH : le manager le voit dans « Mes demandes », avec le motif. */
    public DecisionDto refuserParRh(Long id, String motif) {
        return refuser(demandeDUnManager(id), motif);
    }

    /** Les RH ne décident ici que des demandes des managers. */
    private Demande demandeDUnManager(Long id) {
        Demande demande = charger(id);
        if (!demandeRepository.compteAvecRole(demande.getEmploye().getEmail(), Role.MANAGER)) {
            throw new AccesInterditException("La demande " + demande.getReference()
                    + " n'est pas celle d'un manager : elle est validée par le manager de l'équipe.");
        }
        return demande;
    }

    /* ------------------------------------------------------------ Décision commune */

    /** Approuve la demande ; un congé payé est décompté du solde de l'employé (comme RG-05 du binôme B). */
    private DecisionDto approuver(Demande demande, boolean confirmation) {
        verifierEnAttente(demande);
        verifierEffectif(demande, confirmation);
        if (demande.getType() == TypeAbsence.CONGE_PAYE && demande.getDuree() != null) {
            Employe employe = demande.getEmploye();
            if (employe.getSoldeConge().compareTo(demande.getDuree()) < 0) {
                throw new RegleMetierException("Solde insuffisant : " + employe.getNomComplet() + " a "
                        + employe.getSoldeConge().stripTrailingZeros().toPlainString()
                        + " jour(s) de congé payé pour " + demande.getDuree().stripTrailingZeros().toPlainString()
                        + " jour(s) demandé(s).");
            }
            employe.setSoldeConge(employe.getSoldeConge().subtract(demande.getDuree()));
        }
        demande.setStatut(StatutDemande.APPROUVEE);
        demande.setDateDecision(LocalDateTime.now());
        apresDecision(demande, true, null);
        return versDecision(demande);
    }

    /** Refuse la demande avec un motif communiqué à l'employé. */
    private DecisionDto refuser(Demande demande, String motif) {
        verifierEnAttente(demande);
        demande.setStatut(StatutDemande.REFUSEE);
        demande.setDateDecision(LocalDateTime.now());
        demande.setCommentaireDecision(motif.trim());
        apresDecision(demande, false, motif.trim());
        return versDecision(demande);
    }

    /** RG-09 : sous l'effectif minimal, l'approbation demande une confirmation explicite. */
    private void verifierEffectif(Demande demande, boolean confirmation) {
        if (confirmation) {
            return;
        }
        List<LocalDate> jours = regles.calculerJoursSousEffectif(demande);
        if (!jours.isEmpty()) {
            throw new RegleMetierException("Effectif minimal non respecté sur " + jours.size() + " jour(s) : "
                    + jours.stream().map(DATE::format).collect(Collectors.joining(", "))
                    + ". Confirmez l'approbation pour continuer.");
        }
    }

    private static void verifierEnAttente(Demande demande) {
        if (demande.getStatut() != StatutDemande.EN_ATTENTE) {
            throw new RegleMetierException("La demande " + demande.getReference()
                    + " a déjà été traitée (statut : " + demande.getStatut() + ").");
        }
    }

    private Demande charger(Long id) {
        return demandeRepository.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Demande introuvable (id " + id + ")."));
    }

    private static DemandeAValiderDto versDto(Demande d, java.util.function.Predicate<Employe> propre) {
        Employe e = d.getEmploye();
        return new DemandeAValiderDto(d.getId(), d.getReference(), e.getId(), e.getNomComplet(), d.getType().name(),
                d.getDateDebut(), d.getDateFin(), d.getDuree(), e.getSoldeConge(),
                Boolean.TRUE.equals(d.getJustificatifFourni()), d.getReferenceJustificatif(), d.getMotif(), d.getDateCreation(),
                propre.test(e));
    }

    private static DecisionDto versDecision(Demande d) {
        return new DecisionDto(d.getId(), d.getReference(), d.getStatut().name(), d.getDateDecision());
    }

    /* ------------------------------------------------------------ Mail et journal (M1) */

    /** Après la décision : mail à l'employé et trace dans le journal (envoyés une fois la base à jour). */
    private void apresDecision(Demande demande, boolean approuvee, String motif) {
        String emailEmploye = demande.getEmploye().getEmail();
        String description = libelle(demande.getType()) + " du " + DATE.format(demande.getDateDebut())
                + " au " + DATE.format(demande.getDateFin())
                + (demande.getDuree() != null
                        ? " (" + demande.getDuree().stripTrailingZeros().toPlainString() + " jour(s))"
                        : "");
        String auteur = auteurConnecte();
        Long idDemande = demande.getId();
        TypeAction action = approuvee ? TypeAction.APPROBATION : TypeAction.REFUS;
        String detail = (approuvee ? "EN_ATTENTE -> APPROUVEE : " : "EN_ATTENTE -> REFUSEE : ") + description
                + (motif != null && !motif.isBlank() ? " | motif : " + motif : "");

        executerApresCommit(() -> {
            notifications.decisionPrise(emailEmploye, approuvee, description, motif);
            journal.tracer(auteur, action, emailEmploye, idDemande, detail);
        });
    }

    /** Un mail ou une trace qui échoue ne doit jamais annuler ni faire échouer la décision. */
    private static void executerApresCommit(Runnable action) {
        Runnable sure = () -> {
            try {
                action.run();
            } catch (RuntimeException e) {
                LOG.error("Mail ou journal en échec après la décision : {}", e.getMessage());
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    sure.run();
                }
            });
        } else {
            sure.run();
        }
    }

    private static String auteurConnecte() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return a != null ? a.getName() : null;
    }

    private static String libelle(TypeAbsence type) {
        return switch (type) {
            case CONGE_PAYE -> "Congé payé";
            case CONGE_SANS_SOLDE -> "Congé sans solde";
            case MALADIE -> "Maladie";
            case CONGE_NAISSANCE -> "Congé de naissance";
            case CONGE_DECES -> "Congé de décès";
            default -> type.name();
        };
    }
}