package tn.enetcom.gestionabsences.service;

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
import tn.enetcom.gestionabsences.service.journal.JournalService;
import tn.enetcom.gestionabsences.service.notification.NotificationService;

/**
 * Suivi des demandes (M1) : mail + trace dans le journal, une fois la base à jour.
 * - dépôt d'une demande : mail « demande reçue » au valideur + trace CREATION
 * - annulation : mail au valideur + trace ANNULATION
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

    public SuiviDemandeService(NotificationService notifications, JournalService journal,
            EmployeRepository employeRepository, ValidationRepository validationRepository) {
        this.notifications = notifications;
        this.journal = journal;
        this.employeRepository = employeRepository;
        this.validationRepository = validationRepository;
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