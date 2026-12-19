package tn.enetcom.gestionabsences.dto;

import java.time.LocalDateTime;

/** Résultat d'une décision (approbation ou refus). */
public record DecisionDto(Long id, String reference, String statut, LocalDateTime dateDecision) {
}
