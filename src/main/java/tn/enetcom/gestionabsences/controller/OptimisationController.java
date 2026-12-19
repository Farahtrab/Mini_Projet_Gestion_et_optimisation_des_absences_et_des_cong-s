package tn.enetcom.gestionabsences.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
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
import tn.enetcom.gestionabsences.service.auth.AccesDemandes;
import tn.enetcom.gestionabsences.service.exception.AccesInterditException;
import tn.enetcom.gestionabsences.service.optimization.OptimisationPlanService;

@RestController
@RequestMapping("/api/optimisation")
@CrossOrigin(origins = "*")
public class OptimisationController {

    private final OptimisationPlanService optimisationPlanService;
    private final AccesDemandes acces;

    public OptimisationController(OptimisationPlanService optimisationPlanService, AccesDemandes acces) {
        this.optimisationPlanService = optimisationPlanService;
        this.acces = acces;
    }

    /**
     * Calcule la proposition optimisée (Glouton) et la compare à l'ordre d'arrivée (FIFO).
     * Accessible via POST /api/optimisation/lancer
     */
    @PostMapping("/lancer")
    public ResponseEntity<PlanOptimisationResponseDto> lancerOptimisation(
            @RequestBody OptimisationRequestDto request, Authentication compte) {
        verifierEquipe(request.teamId(), compte);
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
            @RequestParam("fin") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin,
            Authentication compte) {
        verifierEquipe(teamId, compte);
        PlanOptimisationResponseDto plan = optimisationPlanService.planifier(teamId, debut, fin);
        return ResponseEntity.ok(plan);
    }

    /**
     * Valide et applique la proposition sélectionnée par le manager dans la base de données.
     * Accessible via POST /api/optimisation/valider
     */
    @PostMapping("/valider")
    public ResponseEntity<ValidationPlanResponseDto> validerPlan(
            @RequestBody ValidationPlanRequestDto request, Authentication compte) {
        verifierDemandes(request.demandesAccordeesIds(), compte);
        verifierDemandes(request.demandesRefuseesIds(), compte);
        ValidationPlanResponseDto resultat = optimisationPlanService.validerPlan(request);
        return ResponseEntity.ok(resultat);
    }

    /**
     * Scénario 7 (RG-06) : annule une demande approuvée et ré-optimise la période libérée.
     * Accessible via POST /api/optimisation/reoptimiser/{demandeId}
     */
    @PostMapping("/reoptimiser/{demandeId}")
    public ResponseEntity<PlanOptimisationResponseDto> reoptimiserApresAnnulation(
            @PathVariable("demandeId") Long demandeId, Authentication compte) {
        verifierDemandes(List.of(demandeId), compte);
        PlanOptimisationResponseDto plan = optimisationPlanService.reoptimiserApresAnnulation(demandeId);
        return ResponseEntity.ok(plan);
    }

    /** Un manager n'optimise que sa propre équipe. */
    private void verifierEquipe(Long teamId, Authentication compte) {
        if (!acces.equipeDe(compte).equals(teamId)) {
            throw new AccesInterditException("Vous ne pouvez optimiser que les demandes de votre équipe.");
        }
    }

    /** Un manager ne décide que pour son équipe, jamais de sa propre demande (RG-11). */
    private void verifierDemandes(List<Long> ids, Authentication compte) {
        if (ids != null && !ids.stream().allMatch(id -> acces.peutDecider(compte, id))) {
            throw new AccesInterditException("Une des demandes ne peut pas être décidée par vous : "
                    + "elle concerne une autre équipe, ou c'est la vôtre (elle est traitée par les RH).");
        }
    }
}
