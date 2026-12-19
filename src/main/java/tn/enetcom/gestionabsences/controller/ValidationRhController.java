package tn.enetcom.gestionabsences.controller;

import java.util.List;

import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import tn.enetcom.gestionabsences.dto.DecisionDto;
import tn.enetcom.gestionabsences.dto.DemandeAValiderDto;
import tn.enetcom.gestionabsences.dto.RefusRequest;
import tn.enetcom.gestionabsences.service.ValidationService;

/** Validation par les RH des demandes des managers (accès réservé au rôle RH, voir SecurityConfig). */
@RestController
@RequestMapping("/api/validations-rh")
public class ValidationRhController {

    private final ValidationService service;

    public ValidationRhController(ValidationService service) {
        this.service = service;
    }

    /** GET /api/validations-rh : demandes en attente des managers. */
    @GetMapping
    public List<DemandeAValiderDto> enAttente() {
        return service.demandesDesManagersEnAttente();
    }

    @PostMapping("/{id}/approuver")
    public DecisionDto approuver(@PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean confirmer) {
        return service.approuverParRh(id, confirmer);
    }

    @PostMapping("/{id}/refuser")
    public DecisionDto refuser(@PathVariable Long id, @Valid @RequestBody RefusRequest req) {
        return service.refuserParRh(id, req.motif());
    }
}
