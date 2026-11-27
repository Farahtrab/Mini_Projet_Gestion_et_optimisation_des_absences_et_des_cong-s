package tn.enetcom.gestionabsences.service.exception;

/** Action interdite à l'utilisateur connecté (réponse HTTP 403). */
public class AccesInterditException extends RuntimeException {

    public AccesInterditException(String message) {
        super(message);
    }
}
