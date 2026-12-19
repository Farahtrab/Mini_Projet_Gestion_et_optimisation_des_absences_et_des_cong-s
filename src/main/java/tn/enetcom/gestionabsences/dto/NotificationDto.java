package tn.enetcom.gestionabsences.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Notification affichée par la cloche.
 * {@code nature} : A_VALIDER (une demande attend le valideur) ou DECISION (la demande de l'employé est traitée).
 * {@code date} : dépôt de la demande ou date de la décision.
 */
public record NotificationDto(
        String nature,
        Long demandeId,
        String employeNom,
        String type,
        LocalDate dateDebut,
        LocalDate dateFin,
        String statut,
        String motif,
        LocalDateTime date) {
}
