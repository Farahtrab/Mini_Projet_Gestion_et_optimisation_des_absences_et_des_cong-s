package tn.enetcom.gestionabsences.dto;

import java.util.List;

public record ValidationPlanRequestDto(
        List<Long> demandesAccordeesIds,
        List<Long> demandesRefuseesIds,
        String commentaire
) {
}
