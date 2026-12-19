package tn.enetcom.gestionabsences.controller;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import tn.enetcom.gestionabsences.dto.DonneesEcranDto;
import tn.enetcom.gestionabsences.service.DonneesEcranService;

/** GET /api/donnees-ecran : données de la base affichées par les pages, selon le compte connecté. */
@RestController
public class DonneesEcranController {

    private final DonneesEcranService service;

    public DonneesEcranController(DonneesEcranService service) {
        this.service = service;
    }

    @GetMapping("/api/donnees-ecran")
    public DonneesEcranDto donnees(Authentication compte) {
        return service.pour(compte);
    }
}
