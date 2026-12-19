package tn.enetcom.gestionabsences.dto;

import java.time.LocalDateTime;

public record JournalActionDto(
        Long id,
        LocalDateTime date,
        String auteur,
        String action,
        String employe,
        Long demandeId,
        String detail) {
}