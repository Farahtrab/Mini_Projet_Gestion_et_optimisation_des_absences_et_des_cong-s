package tn.enetcom.gestionabsences.controller;

import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import tn.enetcom.gestionabsences.dto.ErreurDto;
import tn.enetcom.gestionabsences.service.exception.AccesInterditException;
import tn.enetcom.gestionabsences.service.exception.RegleMetierException;
import tn.enetcom.gestionabsences.service.exception.RessourceIntrouvableException;

/** Transforme les exceptions des API REST en réponses JSON claires, en français. */
@RestControllerAdvice
public class GestionErreursController {

    private static final Logger LOG = LoggerFactory.getLogger(GestionErreursController.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErreurDto> validation(MethodArgumentNotValidException e) {
        Map<String, String> champs = new LinkedHashMap<>();
        for (FieldError erreur : e.getBindingResult().getFieldErrors()) {
            champs.putIfAbsent(erreur.getField(), erreur.getDefaultMessage());
        }
        String message = champs.size() == 1
                ? champs.values().iterator().next()
                : "Certains champs sont invalides : " + String.join(" ; ", champs.values());
        return reponse(HttpStatus.BAD_REQUEST, message, champs);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErreurDto> jsonIllisible(HttpMessageNotReadableException e) {
        return reponse(HttpStatus.BAD_REQUEST,
                "Données illisibles : vérifiez le format des champs (nombres, dates au format AAAA-MM-JJ).",
                Map.of());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErreurDto> parametreInvalide(MethodArgumentTypeMismatchException e) {
        return reponse(HttpStatus.BAD_REQUEST,
                "Paramètre invalide : « " + e.getName() + " ».", Map.of());
    }

    @ExceptionHandler(RessourceIntrouvableException.class)
    public ResponseEntity<ErreurDto> introuvable(RessourceIntrouvableException e) {
        return reponse(HttpStatus.NOT_FOUND, e.getMessage(), Map.of());
    }

    @ExceptionHandler(RegleMetierException.class)
    public ResponseEntity<ErreurDto> regleMetier(RegleMetierException e) {
        return reponse(HttpStatus.CONFLICT, e.getMessage(), Map.of());
    }

    @ExceptionHandler(AccesInterditException.class)
    public ResponseEntity<ErreurDto> accesInterdit(AccesInterditException e) {
        return reponse(HttpStatus.FORBIDDEN, e.getMessage(), Map.of());
    }

    /** Filet de sécurité : contrainte de base de données violée (clé étrangère, unicité...). */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErreurDto> integrite(DataIntegrityViolationException e) {
        LOG.warn("Violation d'intégrité : {}", e.getMostSpecificCause().getMessage());
        return reponse(HttpStatus.CONFLICT,
                "Opération impossible : cet élément est utilisé ailleurs ou existe déjà.", Map.of());
    }

    private ResponseEntity<ErreurDto> reponse(HttpStatus status, String message, Map<String, String> champs) {
        return ResponseEntity.status(status).body(new ErreurDto(status.value(), message, champs));
    }
}
