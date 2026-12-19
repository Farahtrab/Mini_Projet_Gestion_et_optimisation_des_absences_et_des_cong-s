package tn.enetcom.gestionabsences.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Données envoyées pour créer ou modifier un jour férié. */
public record JourFerieRequest(

        @NotNull(message = "La date est obligatoire.")
        LocalDate date,

        @NotBlank(message = "Le libellé est obligatoire.")
        @Size(max = 100, message = "Le libellé ne doit pas dépasser 100 caractères.")
        String libelle) {
}
