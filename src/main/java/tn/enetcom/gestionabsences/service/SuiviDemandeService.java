package tn.enetcom.gestionabsences.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;
import tn.enetcom.gestionabsences.entity.enums.Role;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.entity.enums.TypeAction;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.repository.ValidationRepository;
import tn.enetcom.gestionabsences.service.auth.AccesDemandes;
import tn.enetcom.gestionabsences.service.exception.AccesInterditException;
import tn.enetcom.gestionabsences.service.journal.JournalService;
import tn.enetcom.gestionabsences.service.notification.NotificationService;

/**
 * Suivi des demandes (M1) : mail + trace dans le journal, une fois la base à jour.
 * - dépôt d'une demande : mail « demande reçue » au valideur + trace CREATION
 * - annulation : mail au valideur + trace ANNULATION
 * - plan d'optimisation validé : mail de décision à l'employé + trace OPTIMISATION, pour chaque demande
 * Le valideur est le manager de l'équipe ; pour la demande d'un manager, ce sont les RH.
 * Un mail ou une trace qui échoue ne doit jamais annuler l'action de l'utilisateur.
 */
@Service
public class SuiviDemandeService {

    private static final Logger LOG = LoggerFactory.getLogger(SuiviDemandeService.class);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH);

    private final NotificationService notifications;
    private final JournalService journal;
    private final EmployeRepository employeRepository;
    private final ValidationRepository validationRepository;
    private final JourOuvreService joursOuvres;

    public SuiviDemandeService(NotificationService notifications, JournalService journal,
            EmployeRepository employeRepository, ValidationRepository validationRepository,
            JourOuvreService joursOuvres) {
        this.notifications = notifications;
        this.journal = journal;
        this.employeRepository = employeRepository;
        this.validationRepository = validationRepository;
        this.joursOuvres = joursOuvres;
    }

    /**
     * À appeler avant les règles de gestion d'une nouvelle demande : ce qui vient du navigateur n'est pas fiable.
     * Le demandeur est le compte connecté (seuls les RH saisissent pour un autre), la demande est toujours
     * nouvelle et en attente, et la durée est recalculée.
     */
    public void avantCreation(Demande demande) {
        Authentication compte = SecurityContextHolder.getContext().getAuthentication();
        boolean rh = compte != null
                && compte.getAuthorities().stream().anyMatch(a -> "ROLE_RH".equals(a.getAuthority()));
        if (compte != null && !rh) {
            demande.setEmploye(employeRepository.findByEmailIgnoreCase(compte.getName())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Aucun employé n'est associé au compte " + compte.getName() + ".")));
        }
        demande.setId(null);
        demande.setStatut(StatutDemande.EN_ATTENTE);
        demande.setDateCreation(LocalDateTime.now());
        demande.setDateDecision(null);
        demande.setCommentaireDecision(null);
        if (demande.getDateDebut() != null && demande.getDateFin() != null) {
            demande.setDuree(BigDecimal.valueOf(
                    joursOuvres.calculerJoursOuvres(demande.getDateDebut(), demande.getDateFin())));
        }
    }

    /** Demande refusée par une règle de gestion : elle n'est pas enregistrée, mais le conflit est gardé au journal. */
    public void refusALaSaisie(Demande demande, String regle) {
        Employe employe = demande.getEmploye();
        if (employe != null && employe.getEmail() != null) {
            // Écrit tout de suite (transaction séparée) : celle de la demande va être annulée.
            journal.tracer(auteurConnecte(), TypeAction.REFUS, employe.getEmail(), null,
                    JournalService.REFUS_A_LA_SAISIE + regle);
        }
    }

    /** À appeler juste après l'enregistrement d'une nouvelle demande. */
    public void apresCreation(Demande demande) {
        Employe employe = demande.getEmploye();
        String description = description(demande);
        String nom = employe.getNomComplet();
        String emailEmploye = employe.getEmail();
        String auteur = auteurConnecte();
        Long idDemande = demande.getId();
        List<String> valideurs = valideurs(employe);

        executerApresCommit(() -> {
            valideurs.forEach(email -> notifications.demandeRecue(email, nom, description));
            journal.tracer(auteur, TypeAction.CREATION, emailEmploye, idDemande, "Demande déposée : " + description);
        });
    }

    /** Seuls les RH saisissent un congé déjà accordé dans le passé. */
    public void verifierSaisieHistorique() {
        Authentication compte = SecurityContextHolder.getContext().getAuthentication();
        if (compte == null || !AccesDemandes.estRh(compte)) {
            throw new AccesInterditException("Seuls les RH peuvent saisir un congé déjà accordé.");
        }
    }

    /** Saisie historique : aucune décision à prendre, donc pas de mail, seulement le journal. */
    public void apresSaisieHistorique(Demande demande) {
        String description = description(demande);
        String emailEmploye = demande.getEmploye().getEmail();
        String auteur = auteurConnecte();
        Long idDemande = demande.getId();
        executerApresCommit(() -> journal.tracer(auteur, TypeAction.CREATION, emailEmploye, idDemande,
                "Congé déjà accordé, saisi par les RH : " + description));
    }

    /** À appeler juste après l'annulation (ancienStatut = statut avant l'annulation). */
    public void apresAnnulation(Demande demande, StatutDemande ancienStatut) {
        Employe employe = demande.getEmploye();
        String description = description(demande);
        String nom = employe.getNomComplet();
        String emailEmploye = employe.getEmail();
        String auteur = auteurConnecte();
        Long idDemande = demande.getId();
        List<String> valideurs = valideurs(employe);
        String detail = ancienStatut + " -> ANNULEE : " + description;

        executerApresCommit(() -> {
            valideurs.forEach(email -> notifications.demandeAnnulee(email, nom, description));
            journal.tracer(auteur, TypeAction.ANNULATION, emailEmploye, idDemande, detail);
        });
    }

    /** À appeler pour chaque demande décidée par un plan d'optimisation validé (motif : seulement pour un refus). */
    public void apresOptimisation(Demande demande, boolean accordee, String motif) {
        String description = description(demande);
        String emailEmploye = demande.getEmploye().getEmail();
        String auteur = auteurConnecte();
        Long idDemande = demande.getId();
        String detail = (accordee ? "Plan validé, demande accordée : " : "Plan validé, demande refusée : ") + description
                + (!accordee && motif != null && !motif.isBlank() ? ". Motif : " + motif : "");

        executerApresCommit(() -> {
            notifications.decisionPrise(emailEmploye, accordee, description, motif);
            journal.tracer(auteur, TypeAction.OPTIMISATION, emailEmploye, idDemande, detail);
        });
    }

    /* ------------------------------------------------------------ Outils */

    /** Manager(s) de l'équipe de l'employé ; pour un manager, les comptes RH. */
    private List<String> valideurs(Employe employe) {
        if (validationRepository.compteAvecRole(employe.getEmail(), Role.MANAGER)) {
            return validationRepository.emailsDesComptes(Role.RH);
        }
        List<String> managers = validationRepository.emailsDesComptes(Role.MANAGER);
        return employeRepository.findByEquipeIdOrderByNomAscPrenomAsc(employe.getEquipe().getId()).stream()
                .map(Employe::getEmail)
                .filter(email -> managers.contains(email.toLowerCase()))
                .filter(email -> !email.equalsIgnoreCase(employe.getEmail()))
                .toList();
    }

    private static String description(Demande d) {
        return libelle(d.getType()) + " du " + DATE.format(d.getDateDebut()) + " au " + DATE.format(d.getDateFin())
                + (d.getDuree() != null ? " (" + d.getDuree().stripTrailingZeros().toPlainString() + " jour(s))" : "");
    }

    private static void executerApresCommit(Runnable action) {
        Runnable sure = () -> {
            try {
                action.run();
            } catch (RuntimeException e) {
                LOG.error("Mail ou journal en échec : {}", e.getMessage());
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