package tn.enetcom.gestionabsences.dto;

import java.util.List;

public record ResultatOptimisation(
        List<DemandeScoree> accordees,
        List<DemandeScoree> refusees,
        int valeur) {
}