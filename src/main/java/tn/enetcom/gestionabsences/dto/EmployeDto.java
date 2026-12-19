package tn.enetcom.gestionabsences.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Employé renvoyé par l'API. L'ancienneté est calculée depuis la date d'embauche. */
public record EmployeDto(
        Long id,
        String matricule,
        String nom,
        String prenom,
        String email,
        LocalDate dateEmbauche,
        Integer anciennete,
        BigDecimal soldeConge,
        boolean actif,
        String role,
        Long equipeId,
        String equipeNom) {
}
