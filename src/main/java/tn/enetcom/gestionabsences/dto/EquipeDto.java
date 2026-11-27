package tn.enetcom.gestionabsences.dto;

/** Équipe renvoyée par l'API, avec le nombre de membres. */
public record EquipeDto(
        Long id,
        String nom,
        Integer effectifMinimal,
        long nombreEmployes) {
}
