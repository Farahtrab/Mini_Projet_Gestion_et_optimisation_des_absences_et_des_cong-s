package tn.enetcom.gestionabsences.service.exception;

/** Élément demandé absent de la base (renvoyé en HTTP 404). */
public class RessourceIntrouvableException extends RuntimeException {

    public RessourceIntrouvableException(String message) {
        super(message);
    }
}
