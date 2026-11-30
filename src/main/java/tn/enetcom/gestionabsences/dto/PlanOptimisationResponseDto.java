package tn.enetcom.gestionabsences.dto;

import java.time.LocalDate;
import java.util.List;

public record PlanOptimisationResponseDto(
        Long teamId,
        LocalDate dateDebut,
        LocalDate dateFin,
        int effectifTotal,
        int effectifMinimal,
        List<DemandeOptimiseeItemDto> items,
        int valeurOptimisee,
        List<DemandeOptimiseeItemDto> fifo,
        int valeurFifo,
        int gain,
        String methode
) {
}
