package tn.enetcom.gestionabsences.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Motif du refus, communiqué à l'employé. */
public record RefusRequest(
        @NotBlank(message = "Le motif du refus est obligatoire.")
        @Size(max = 500, message = "Le motif ne doit pas dépasser 500 caractères.")
        String motif) {
}
