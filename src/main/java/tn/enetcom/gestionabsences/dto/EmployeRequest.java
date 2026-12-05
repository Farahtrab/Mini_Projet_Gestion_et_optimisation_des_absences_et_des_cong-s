package tn.enetcom.gestionabsences.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import tn.enetcom.gestionabsences.entity.enums.RoleEmploye;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

/** Données envoyées pour créer ou modifier un employé. */
public record EmployeRequest(

        @NotBlank(message = "Le matricule est obligatoire.")
        @Size(max = 30, message = "Le matricule ne doit pas dépasser 30 caractères.")
        String matricule,

        @NotBlank(message = "Le nom est obligatoire.")
        @Size(max = 100, message = "Le nom ne doit pas dépasser 100 caractères.")
        String nom,

        @NotBlank(message = "Le prénom est obligatoire.")
        @Size(max = 100, message = "Le prénom ne doit pas dépasser 100 caractères.")
        String prenom,

        @NotBlank(message = "L'e-mail est obligatoire.")
        @Email(message = "L'e-mail n'est pas valide.")
        @Size(max = 150, message = "L'e-mail ne doit pas dépasser 150 caractères.")
        String email,

        @NotNull(message = "La date d'embauche est obligatoire.")
        @PastOrPresent(message = "La date d'embauche ne peut pas être dans le futur.")
        LocalDate dateEmbauche,

        @NotNull(message = "Le solde de congé payé est obligatoire.")
        @DecimalMin(value = "0", message = "Le solde de congé payé ne peut pas être négatif.")
        @Digits(integer = 3, fraction = 2, message = "Le solde de congé payé doit avoir au plus 2 décimales (ex. 10.5).")
        BigDecimal soldeConge,

        /** Optionnel : actif par défaut. */
        Boolean actif,
        /** Optionnel : EMPLOYE par défaut (MANAGER ou RH sinon). */
        RoleEmploye role,

        @NotNull(message = "L'équipe est obligatoire.")
        Long equipeId) {
}
