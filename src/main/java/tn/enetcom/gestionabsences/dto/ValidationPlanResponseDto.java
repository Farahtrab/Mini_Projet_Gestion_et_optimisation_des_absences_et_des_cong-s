package tn.enetcom.gestionabsences.dto;

public record ValidationPlanResponseDto(
        int nbApprouvees,
        int nbRefusees,
        String message
) {
}
