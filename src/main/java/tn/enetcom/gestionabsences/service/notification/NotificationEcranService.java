package tn.enetcom.gestionabsences.service.notification;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.enetcom.gestionabsences.dto.DemandeAValiderDto;
import tn.enetcom.gestionabsences.dto.MaDemandeDto;
import tn.enetcom.gestionabsences.dto.NotificationDto;
import tn.enetcom.gestionabsences.entity.enums.Role;
import tn.enetcom.gestionabsences.entity.enums.StatutDemande;
import tn.enetcom.gestionabsences.repository.EmployeRepository;
import tn.enetcom.gestionabsences.service.ValidationService;

/**
 * Notifications en temps réel (M1, sprint 6), lues par la cloche toutes les 10 secondes.
 * - Valideur (manager de l'équipe, ou RH pour les managers) : demandes en attente de sa décision.
 * - Employé : décisions prises sur ses demandes depuis 30 jours.
 * Tout est lu dans la table des demandes : aucune table supplémentaire.
 */
@Service
public class NotificationEcranService {

    private static final int JOURS_AFFICHES = 30;
    private static final Set<String> DECISIONS =
            Set.of(StatutDemande.APPROUVEE.name(), StatutDemande.REFUSEE.name());

    private final ValidationService validations;
    private final EmployeRepository employeRepository;

    public NotificationEcranService(ValidationService validations, EmployeRepository employeRepository) {
        this.validations = validations;
        this.employeRepository = employeRepository;
    }

    /** Notifications du compte connecté, les plus récentes en premier. */
    @Transactional(readOnly = true)
    public List<NotificationDto> pour(String email, Role role) {
        List<NotificationDto> notifications = new ArrayList<>();
        if (role == Role.RH) {
            validations.demandesDesManagersEnAttente().forEach(d -> notifications.add(aValider(d)));
        }
        // Un compte sans fiche employé n'a ni équipe ni demande.
        if (employeRepository.findByEmailIgnoreCase(email).isPresent()) {
            if (role == Role.MANAGER) {
                validations.demandesEnAttente(email).stream()
                        .filter(d -> !d.propreDemande())
                        .forEach(d -> notifications.add(aValider(d)));
            }
            LocalDateTime limite = LocalDateTime.now().minusDays(JOURS_AFFICHES);
            validations.mesDemandes(email).stream()
                    .filter(d -> DECISIONS.contains(d.statut()))
                    .filter(d -> d.dateDecision() != null && d.dateDecision().isAfter(limite))
                    .forEach(d -> notifications.add(decision(d)));
        }
        notifications.sort(Comparator.comparing(NotificationDto::date).reversed());
        return notifications;
    }

    private static NotificationDto aValider(DemandeAValiderDto d) {
        return new NotificationDto("A_VALIDER", d.id(), d.employeNom(), d.type(), d.dateDebut(), d.dateFin(),
                StatutDemande.EN_ATTENTE.name(), null, d.dateCreation());
    }

    private static NotificationDto decision(MaDemandeDto d) {
        return new NotificationDto("DECISION", d.id(), null, d.type(), d.dateDebut(), d.dateFin(),
                d.statut(), d.commentaireDecision(), d.dateDecision());
    }
}
