package tn.enetcom.gestionabsences.service.optimization;

import java.util.List;

import org.springframework.stereotype.Service;

import tn.enetcom.gestionabsences.dto.DemandeEvaluee;

@Service
public class ScoreService {

    /** score = 5 x rotation + min(anciennete, 10) */
    public int calculerScore(int anciennete, boolean congeMemeMoisAnPasse) {
        int rotation = congeMemeMoisAnPasse ? 0 : 1;
        return 5 * rotation + Math.min(anciennete, 10);
    }

    /** valeur d'une demande = score x jours ouvres */
    public int valeurDemande(int score, int joursOuvres) {
        return score * joursOuvres;
    }

    /** valeur d'une planification = somme des valeurs des demandes accordees */
    public int valeurPlanification(List<DemandeEvaluee> accordees) {
        int total = 0;
        for (DemandeEvaluee d : accordees) {
            total += valeurDemande(d.score(), d.joursOuvres());
        }
        return total;
    }
}