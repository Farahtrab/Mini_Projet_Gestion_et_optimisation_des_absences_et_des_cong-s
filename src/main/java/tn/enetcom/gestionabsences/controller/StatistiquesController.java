package tn.enetcom.gestionabsences.controller;

import java.time.YearMonth;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import tn.enetcom.gestionabsences.dto.TableauStatistiquesDto;
import tn.enetcom.gestionabsences.service.statistiques.StatistiquesService;

@RestController
@RequestMapping("/api/statistiques")
public class StatistiquesController {

    private final StatistiquesService statistiquesService;

    public StatistiquesController(StatistiquesService statistiquesService) {
        this.statistiquesService = statistiquesService;
    }

    /** Exemple : GET /api/statistiques?mois=2027-07&teamId=1 (sans teamId : toutes les équipes) */
    @GetMapping
    public TableauStatistiquesDto tableau(
            @RequestParam("mois") YearMonth mois,
            @RequestParam(name = "teamId", required = false) Long teamId) {
        return statistiquesService.tableau(teamId, mois);
    }
}
