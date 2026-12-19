package tn.enetcom.gestionabsences.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import tn.enetcom.gestionabsences.dto.JourFerieDto;
import tn.enetcom.gestionabsences.dto.JourFerieRequest;
import tn.enetcom.gestionabsences.service.JourFerieService;

@RestController
@RequestMapping("/api/jours-feries")
public class JourFerieController {

    private final JourFerieService service;

    public JourFerieController(JourFerieService service) {
        this.service = service;
    }

    /** GET /api/jours-feries?annee=2027 (paramètre optionnel). */
    @GetMapping
    public List<JourFerieDto> lister(@RequestParam(required = false) Integer annee) {
        return service.lister(annee);
    }

    @GetMapping("/{id}")
    public JourFerieDto trouver(@PathVariable Long id) {
        return service.trouver(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public JourFerieDto creer(@Valid @RequestBody JourFerieRequest req) {
        return service.creer(req);
    }

    @PutMapping("/{id}")
    public JourFerieDto modifier(@PathVariable Long id, @Valid @RequestBody JourFerieRequest req) {
        return service.modifier(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable Long id) {
        service.supprimer(id);
    }
}
