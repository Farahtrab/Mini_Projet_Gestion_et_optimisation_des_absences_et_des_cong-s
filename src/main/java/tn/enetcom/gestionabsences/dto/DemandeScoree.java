package tn.enetcom.gestionabsences.dto;

import tn.enetcom.gestionabsences.entity.Demande;

public record DemandeScoree(Demande demande, int score, int joursOuvres) {
}