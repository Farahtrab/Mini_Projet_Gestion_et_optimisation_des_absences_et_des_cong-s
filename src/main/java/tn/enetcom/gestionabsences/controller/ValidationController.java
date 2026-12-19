package tn.enetcom.gestionabsences.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import tn.enetcom.gestionabsences.dto.DecisionDto;
import tn.enetcom.gestionabsences.dto.DemandeAValiderDto;
import tn.enetcom.gestionabsences.dto.MaDemandeDto;
import tn.enetcom.gestionabsences.dto.RefusRequest;
import tn.enetcom.gestionabsences.service.ValidationService;

/** Validation des demandes par le manager (accès réservé au rôle MANAGER, voir SecurityConfig). */
@RestController
@RequestMapping("/api/validations")
public class ValidationController {

    private final ValidationService service;

    public ValidationController(ValidationService service) {
        this.service = service;
    }

    /** GET /api/validations/mes-demandes : demandes du manager, avec la décision des RH (motif du refus). */
    @GetMapping("/mes-demandes")
    public List<MaDemandeDto> mesDemandes(Principal principal) {
        return service.mesDemandes(principal.getName());
    }

    /** GET /api/validations : demandes en attente de l'équipe du manager connecté. */
    @GetMapping
    public List<DemandeAValiderDto> enAttente(Principal principal) {
        return service.demandesEnAttente(principal.getName());
    }

    @PostMapping("/{id}/approuver")
    public DecisionDto approuver(@PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean confirmer, Principal principal) {
        return service.approuver(id, principal.getName(), confirmer);
    }

    @PostMapping("/{id}/refuser")
    public DecisionDto refuser(@PathVariable Long id, @Valid @RequestBody RefusRequest req, Principal principal) {
        return service.refuser(id, req.motif(), principal.getName());
    }
}
