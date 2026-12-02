package tn.enetcom.gestionabsences.controller;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import tn.enetcom.gestionabsences.dto.StatistiquesDto;
import tn.enetcom.gestionabsences.service.StatistiquesService;
import tn.enetcom.gestionabsences.service.exception.RegleMetierException;

/**
 * GET /api/statistiques?mois=2027-07 (mois optionnel : mois courant) et equipeId optionnel (RH seulement).
 * Réservé aux managers et aux RH par SecurityConfig ; un manager ne voit que son équipe.
 */
@RestController
@RequestMapping("/api/statistiques")
public class StatistiquesController {

    private final StatistiquesService service;

    public StatistiquesController(StatistiquesService service) {
        this.service = service;
    }

    @GetMapping
    public StatistiquesDto statistiques(@RequestParam(required = false) String mois,
            @RequestParam(required = false) Long equipeId, Authentication auth) {
        YearMonth periode;
        try {
            periode = mois == null || mois.isBlank() ? YearMonth.now() : YearMonth.parse(mois.trim());
        } catch (DateTimeParseException e) {
            throw new RegleMetierException("Mois invalide : utilisez le format AAAA-MM (par exemple 2027-07).");
        }
        boolean rh = auth.getAuthorities().stream().anyMatch(a -> "ROLE_RH".equals(a.getAuthority()));
        return rh ? service.pourRh(periode, equipeId) : service.pourManager(auth.getName(), periode);
    }
}