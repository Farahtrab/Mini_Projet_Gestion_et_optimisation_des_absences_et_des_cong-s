package tn.enetcom.gestionabsences.controller;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import tn.enetcom.gestionabsences.dto.StatistiquesDto;
import tn.enetcom.gestionabsences.dto.TableauStatistiquesDto;
import tn.enetcom.gestionabsences.service.StatistiquesService;
import tn.enetcom.gestionabsences.service.auth.AccesDemandes;
import tn.enetcom.gestionabsences.service.exception.RegleMetierException;

/**
 * Statistiques, réservées aux managers et aux RH par SecurityConfig ; un manager ne voit que son équipe.
 * - GET /api/statistiques : page Statistiques, chiffres par équipe, taux d'acceptation et conflits (binôme A)
 * - GET /api/statistiques/tableau : tableau calculé par le binôme C
 */
@RestController
@RequestMapping("/api/statistiques")
public class StatistiquesController {

    private final tn.enetcom.gestionabsences.service.statistiques.StatistiquesService tableau;
    private final StatistiquesService resume;
    private final AccesDemandes acces;

    public StatistiquesController(tn.enetcom.gestionabsences.service.statistiques.StatistiquesService tableau,
            StatistiquesService resume, AccesDemandes acces) {
        this.tableau = tableau;
        this.resume = resume;
        this.acces = acces;
    }

    /** Exemple : GET /api/statistiques/tableau?mois=2027-07&teamId=1 (sans teamId : toutes les équipes, RH seulement) */
    @GetMapping("/tableau")
    public TableauStatistiquesDto tableau(@RequestParam(required = false) String mois,
            @RequestParam(name = "teamId", required = false) Long teamId, Authentication auth) {
        return tableau.tableau(AccesDemandes.estRh(auth) ? teamId : acces.equipeDe(auth), periode(mois));
    }

    /** Exemple : GET /api/statistiques?mois=2027-07&equipeId=1 (equipeId : RH seulement) */
    @GetMapping
    public StatistiquesDto resume(@RequestParam(required = false) String mois,
            @RequestParam(required = false) Long equipeId, Authentication auth) {
        YearMonth periode = periode(mois);
        return AccesDemandes.estRh(auth) ? resume.pourRh(periode, equipeId) : resume.pourManager(auth.getName(), periode);
    }

    private static YearMonth periode(String mois) {
        try {
            return mois == null || mois.isBlank() ? YearMonth.now() : YearMonth.parse(mois.trim());
        } catch (DateTimeParseException e) {
            throw new RegleMetierException("Mois invalide : utilisez le format AAAA-MM (par exemple 2027-07).");
        }
    }
}
