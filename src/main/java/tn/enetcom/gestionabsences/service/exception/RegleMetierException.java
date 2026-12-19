package tn.enetcom.gestionabsences.service.exception;

/**
 * Règle de gestion non respectée : doublon, suppression impossible, etc.
 * Renvoyée en HTTP 409 (conflit).
 */
public class RegleMetierException extends RuntimeException {

    public RegleMetierException(String message) {
        super(message);
    }
}
