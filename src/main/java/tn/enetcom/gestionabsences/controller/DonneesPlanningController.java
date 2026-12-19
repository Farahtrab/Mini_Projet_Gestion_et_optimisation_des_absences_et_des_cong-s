package tn.enetcom.gestionabsences.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import tn.enetcom.gestionabsences.service.calendar.DonneesPlanningService;

@RestController
public class DonneesPlanningController {

    private final DonneesPlanningService donneesPlanningService;

    public DonneesPlanningController(DonneesPlanningService donneesPlanningService) {
        this.donneesPlanningService = donneesPlanningService;
    }

    /** Exemple : GET /api/planning/donnees?prenom=Karim */
    @GetMapping("/api/planning/donnees")
    public ResponseEntity<?> donnees(@RequestParam("prenom") String prenom) {
        try {
            return ResponseEntity.ok(donneesPlanningService.pour(prenom));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
}
