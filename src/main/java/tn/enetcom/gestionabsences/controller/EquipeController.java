package tn.enetcom.gestionabsences.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import tn.enetcom.gestionabsences.dto.EquipeDto;
import tn.enetcom.gestionabsences.dto.EquipeRequest;
import tn.enetcom.gestionabsences.service.EquipeService;

@RestController
@RequestMapping("/api/equipes")
public class EquipeController {

    private final EquipeService service;

    public EquipeController(EquipeService service) {
        this.service = service;
    }

    @GetMapping
    public List<EquipeDto> lister() {
        return service.lister();
    }

    @GetMapping("/{id}")
    public EquipeDto trouver(@PathVariable Long id) {
        return service.trouver(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EquipeDto creer(@Valid @RequestBody EquipeRequest req) {
        return service.creer(req);
    }

    @PutMapping("/{id}")
    public EquipeDto modifier(@PathVariable Long id, @Valid @RequestBody EquipeRequest req) {
        return service.modifier(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable Long id) {
        service.supprimer(id);
    }
}
