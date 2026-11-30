package tn.enetcom.gestionabsences.service.statistiques;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import tn.enetcom.gestionabsences.dto.StatistiquesMois;
import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.service.JourOuvreService;

@Service
public class StatistiquesService {

    private final JourOuvreService jourOuvreService;

    public StatistiquesService(JourOuvreService jourOuvreService) {
        this.jourOuvreService = jourOuvreService;
    }

    /**
     * @param approuvees    demandes deja approuvees qui touchent le mois
     * @param effectifEquipe nombre de membres de l'equipe
     * @param mois          le mois etudie
     */
    public StatistiquesMois calculerMois(List<Demande> approuvees, int effectifEquipe, YearMonth mois) {
        LocalDate premier = mois.atDay(1);
        LocalDate dernier = mois.atEndOfMonth();

        Map<TypeAbsence, Integer> parType = new EnumMap<>(TypeAbsence.class);
        int total = 0;

        for (Demande d : approuvees) {
            // On ne compte que les jours qui tombent dans le mois
            LocalDate debut = d.getDateDebut().isAfter(premier) ? d.getDateDebut() : premier;
            LocalDate fin = d.getDateFin().isBefore(dernier) ? d.getDateFin() : dernier;
            if (debut.isAfter(fin)) {
                continue;
            }
            int jours = jourOuvreService.calculerJoursOuvres(debut, fin);
            parType.merge(d.getType(), jours, Integer::sum);
            total += jours;
        }

        int joursOuvresDuMois = jourOuvreService.calculerJoursOuvres(premier, dernier);
        int capacite = effectifEquipe * joursOuvresDuMois;
        double taux = capacite == 0 ? 0 : 100.0 * total / capacite;

        return new StatistiquesMois(parType, total, joursOuvresDuMois, taux);
    }
}