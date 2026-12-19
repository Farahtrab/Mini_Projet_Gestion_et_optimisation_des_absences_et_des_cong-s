package tn.enetcom.gestionabsences.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;

/** Données affichées par la page /stats pour un mois et une équipe (ou toutes). */
public record TableauStatistiquesDto(
        String mois,
        int effectif,
        StatistiquesMois statistiques,
        List<EquipeOptionDto> equipes,
        List<JoursEquipe> joursParEquipe,
        Map<TypeAbsence, Decisions> decisionsParType,
        List<PointEvolution> evolution,
        List<SoldeEmploye> soldes) {

    public record JoursEquipe(String equipe, int jours) {
    }

    public record Decisions(int approuvees, int refusees) {
    }

    public record PointEvolution(String mois, double taux) {
    }

    public record SoldeEmploye(String nom, String equipe, int anciennete, BigDecimal solde) {
    }
}
