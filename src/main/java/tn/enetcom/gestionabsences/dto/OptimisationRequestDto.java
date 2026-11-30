package tn.enetcom.gestionabsences.dto;

import java.time.LocalDate;

public record OptimisationRequestDto(
        Long teamId,
        LocalDate dateDebut,
        LocalDate dateFin
) {
}
