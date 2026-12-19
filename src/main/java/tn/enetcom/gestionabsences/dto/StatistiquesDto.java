package tn.enetcom.gestionabsences.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Statistiques d'un mois (écran « Statistiques »).
 * - total : chiffres cumulés des équipes demandées (cartes, graphique par type, taux d'acceptation)
 * - equipes : mêmes chiffres, équipe par équipe (graphique « Jours par équipe »)
 * - evolution : taux d'absentéisme des 6 derniers mois, mois demandé compris
 * - soldes : soldes de congé payé restants des employés concernés
 */
public record StatistiquesDto(
        String mois,
        int joursOuvresDuMois,
        Resume total,
        List<EquipeStatistiques> equipes,
        List<PointEvolution> evolution,
        List<SoldeEmploye> soldes) {

    public record Resume(
            int effectif,
            int joursAbsence,
            Map<String, Integer> joursParType,
            double tauxAbsenteisme,
            int demandesApprouvees,
            int demandesRefusees,
            Double tauxAcceptation,
            int conflitsDetectes,
            Map<String, Decisions> decisionsParType) {
    }

    /** Demandes décidées d'un type (graphique « Demandes acceptées / refusées », filtre par type). */
    public record Decisions(int approuvees, int refusees) {
    }

    public record EquipeStatistiques(Long equipeId, String equipeNom, Resume resume) {
    }

    public record PointEvolution(String mois, double tauxAbsenteisme) {
    }

    public record SoldeEmploye(
            Long employeId,
            String nom,
            Long equipeId,
            String equipeNom,
            Integer anciennete,
            BigDecimal soldeConge) {
    }
}