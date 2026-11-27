package tn.enetcom.gestionabsences.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import tn.enetcom.gestionabsences.dto.EmployeDto;
import tn.enetcom.gestionabsences.dto.EmployeRequest;
import tn.enetcom.gestionabsences.service.EmployeService;

@RestController
@RequestMapping("/api/employes")
public class EmployeController {

    private final EmployeService service;

    public EmployeController(EmployeService service) {
        this.service = service;
    }

    /** GET /api/employes?equipeId=1 (paramètre optionnel). */
    @GetMapping
    public List<EmployeDto> lister(@RequestParam(required = false) Long equipeId) {
        return service.lister(equipeId);
    }

    @GetMapping("/{id}")
    public EmployeDto trouver(@PathVariable Long id) {
        return service.trouver(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EmployeDto creer(@Valid @RequestBody EmployeRequest req) {
        return service.creer(req);
    }

    @PutMapping("/{id}")
    public EmployeDto modifier(@PathVariable Long id, @Valid @RequestBody EmployeRequest req) {
        return service.modifier(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable Long id) {
        service.supprimer(id);
    }
}
