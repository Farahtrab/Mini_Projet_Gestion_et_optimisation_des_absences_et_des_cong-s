package tn.enetcom.gestionabsences.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Demande du manager connecté, avec la décision des RH (statut, date et motif du refus). */
public record MaDemandeDto(
        Long id,
        String reference,
        String type,
        LocalDate dateDebut,
        LocalDate dateFin,
        BigDecimal duree,
        String statut,
        LocalDateTime dateCreation,
        LocalDateTime dateDecision,
        String commentaireDecision) {
}
