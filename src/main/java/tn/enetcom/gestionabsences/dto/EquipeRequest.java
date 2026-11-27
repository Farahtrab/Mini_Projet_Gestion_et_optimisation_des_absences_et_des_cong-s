package tn.enetcom.gestionabsences.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Données envoyées pour créer ou modifier une équipe. */
public record EquipeRequest(

        @NotBlank(message = "Le nom de l'équipe est obligatoire.")
        @Size(max = 100, message = "Le nom de l'équipe ne doit pas dépasser 100 caractères.")
        String nom,

        @NotNull(message = "L'effectif minimal est obligatoire.")
        @Min(value = 1, message = "L'effectif minimal doit être au moins de 1.")
        Integer effectifMinimal) {
}
