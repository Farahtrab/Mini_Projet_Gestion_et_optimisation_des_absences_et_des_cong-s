package tn.enetcom.gestionabsences.dto;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Réponse d'erreur renvoyée par toutes les API REST.
 *
 * @param status  code HTTP
 * @param message message principal, en français, affichable tel quel
 * @param champs  erreurs de validation par champ (vide si aucune)
 */
public record ErreurDto(int status, String message, Map<String, String> champs, LocalDateTime horodatage) {

    public ErreurDto(int status, String message) {
        this(status, message, Map.of(), LocalDateTime.now());
    }

    public ErreurDto(int status, String message, Map<String, String> champs) {
        this(status, message, champs, LocalDateTime.now());
    }
}
