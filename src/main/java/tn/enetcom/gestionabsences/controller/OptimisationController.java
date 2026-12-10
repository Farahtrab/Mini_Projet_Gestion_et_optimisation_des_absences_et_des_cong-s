package tn.enetcom.gestionabsences.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import tn.enetcom.gestionabsences.dto.OptimisationRequestDto;
import tn.enetcom.gestionabsences.dto.PlanOptimisationResponseDto;
import tn.enetcom.gestionabsences.dto.ValidationPlanRequestDto;
import tn.enetcom.gestionabsences.dto.ValidationPlanResponseDto;
import tn.enetcom.gestionabsences.service.optimization.OptimisationPlanService;

@RestController
@RequestMapping("/api/optimisation")
@CrossOrigin(origins = "*")
public class OptimisationController {

    private final OptimisationPlanService optimisationPlanService;

    public OptimisationController(OptimisationPlanService optimisationPlanService) {
        this.optimisationPlanService = optimisationPlanService;
    }

    /**
     * Calcule la proposition optimisée (Glouton) et la compare à l'ordre d'arrivée (FIFO).
     * Accessible via POST /api/optimisation/lancer
     */
    @PostMapping("/lancer")
    public ResponseEntity<PlanOptimisationResponseDto> lancerOptimisation(
            @RequestBody OptimisationRequestDto request) {
        PlanOptimisationResponseDto plan = optimisationPlanService.planifier(
                request.teamId(),
                request.dateDebut(),
                request.dateFin()
        );
        return ResponseEntity.ok(plan);
    }

    /**
     * Version GET pratique pour tester rapidement ou interroger l'optimisation par URL.
     * Accessible via GET /api/optimisation/apercu?teamId=1&debut=2027-08-16&fin=2027-08-20
     */
    @GetMapping("/apercu")
    public ResponseEntity<PlanOptimisationResponseDto> apercuOptimisation(
            @RequestParam("teamId") Long teamId,
            @RequestParam("debut") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
            @RequestParam("fin") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin) {
        PlanOptimisationResponseDto plan = optimisationPlanService.planifier(teamId, debut, fin);
        return ResponseEntity.ok(plan);
    }

    /**
     * Valide et applique la proposition sélectionnée par le manager dans la base de données.
     * Accessible via POST /api/optimisation/valider
     */
    @PostMapping("/valider")
    public ResponseEntity<ValidationPlanResponseDto> validerPlan(
            @RequestBody ValidationPlanRequestDto request) {
        ValidationPlanResponseDto resultat = optimisationPlanService.validerPlan(request);
        return ResponseEntity.ok(resultat);
    }

    /**
     * Scénario 7 (RG-06) : annule une demande approuvée et ré-optimise la période libérée.
     * Accessible via POST /api/optimisation/reoptimiser/{demandeId}
     */
    @PostMapping("/reoptimiser/{demandeId}")
    public ResponseEntity<PlanOptimisationResponseDto> reoptimiserApresAnnulation(
            @PathVariable("demandeId") Long demandeId) {
        PlanOptimisationResponseDto plan = optimisationPlanService.reoptimiserApresAnnulation(demandeId);
        return ResponseEntity.ok(plan);
    }
}
