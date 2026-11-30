package tn.enetcom.gestionabsences.dto;

import java.time.LocalDate;

public record DemandeOptimiseeItemDto(
        Long demandeId,
        Long employeId,
        String employeNom,
        LocalDate dateDebut,
        LocalDate dateFin,
        int joursOuvres,
        int score,
        boolean rotation,
        int valeur,
        boolean granted,
        String motifRefus
) {
}
