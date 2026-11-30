package tn.enetcom.gestionabsences.dto;

import java.util.Map;

import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;

public record StatistiquesMois(
        Map<TypeAbsence, Integer> joursParType,
        int totalJoursAbsence,
        int joursOuvresDuMois,
        double tauxAbsenteisme) {
}