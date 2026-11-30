package tn.enetcom.gestionabsences.service.optimization;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;

import tn.enetcom.gestionabsences.dto.ComparaisonOptimisation;
import tn.enetcom.gestionabsences.dto.DemandeEvaluee;
import tn.enetcom.gestionabsences.dto.DemandeScoree;
import tn.enetcom.gestionabsences.dto.ResultatOptimisation;
import tn.enetcom.gestionabsences.entity.Demande;

@Service
public class OptimisationService {

    private final ScoreService scoreService;

    public OptimisationService(ScoreService scoreService) {
        this.scoreService = scoreService;
    }

    /** Glouton : tri par score decroissant, puis on accorde tant que l'effectif minimal est respecte. */
    public ResultatOptimisation optimiserGlouton(
            List<Demande> demandes,
            List<Demande> dejaApprouvees,
            int effectifEquipe,
            int effectifMinimal,
            Set<Long> employesAvecCongeAnPasse,
            Set<LocalDate> joursFeries) {

        List<DemandeScoree> evaluees = evaluer(demandes, employesAvecCongeAnPasse);
        evaluees.sort((a, b) -> Integer.compare(b.score(), a.score()));

        return decider(evaluees, dejaApprouvees, effectifEquipe, effectifMinimal, joursFeries);
    }

    /** Ordre d'arrivee : meme regle d'effectif minimal, mais sans tri par score. */
    public ResultatOptimisation traiterParOrdreArrivee(
            List<Demande> demandes,
            List<Demande> dejaApprouvees,
            int effectifEquipe,
            int effectifMinimal,
            Set<Long> employesAvecCongeAnPasse,
            Set<LocalDate> joursFeries) {

        List<Demande> dansLOrdre = new ArrayList<>(demandes);
        dansLOrdre.sort(Comparator.comparing(Demande::getDateCreation));

        List<DemandeScoree> evaluees = evaluer(dansLOrdre, employesAvecCongeAnPasse);

        return decider(evaluees, dejaApprouvees, effectifEquipe, effectifMinimal, joursFeries);
    }

    /** Les deux methodes cote a cote, pour l'ecran de comparaison. */
    public ComparaisonOptimisation comparer(
            List<Demande> demandes,
            List<Demande> dejaApprouvees,
            int effectifEquipe,
            int effectifMinimal,
            Set<Long> employesAvecCongeAnPasse,
            Set<LocalDate> joursFeries) {

        return new ComparaisonOptimisation(
                optimiserGlouton(demandes, dejaApprouvees, effectifEquipe, effectifMinimal,
                        employesAvecCongeAnPasse, joursFeries),
                traiterParOrdreArrivee(demandes, dejaApprouvees, effectifEquipe, effectifMinimal,
                        employesAvecCongeAnPasse, joursFeries));
    }

    /** Donne a chaque demande son score et son nombre de jours ouvres (ordre conserve). */
    private List<DemandeScoree> evaluer(List<Demande> demandes, Set<Long> employesAvecCongeAnPasse) {
        List<DemandeScoree> evaluees = new ArrayList<>();
        for (Demande d : demandes) {
            boolean congeAnPasse = employesAvecCongeAnPasse.contains(d.getEmploye().getId());
            int score = scoreService.calculerScore(d.getEmploye().getAnciennete(), congeAnPasse);
            evaluees.add(new DemandeScoree(d, score, d.getDuree().intValue()));
        }
        return evaluees;
    }

    /** Parcourt les demandes dans l'ordre donne et accorde chacune si l'effectif minimal le permet. */
    private ResultatOptimisation decider(
            List<DemandeScoree> dansLOrdre,
            List<Demande> dejaApprouvees,
            int effectifEquipe,
            int effectifMinimal,
            Set<LocalDate> joursFeries) {

        int absentsMax = effectifEquipe - effectifMinimal;

        Map<LocalDate, Integer> absents = new HashMap<>();
        for (Demande d : dejaApprouvees) {
            marquer(absents, d, joursFeries);
        }

        List<DemandeScoree> accordees = new ArrayList<>();
        List<DemandeScoree> refusees = new ArrayList<>();

        for (DemandeScoree e : dansLOrdre) {
            if (peutEtreAccordee(e.demande(), absents, absentsMax, joursFeries)) {
                marquer(absents, e.demande(), joursFeries);
                accordees.add(e);
            } else {
                refusees.add(e);
            }
        }

        List<DemandeEvaluee> pourValeur = new ArrayList<>();
        for (DemandeScoree e : accordees) {
            pourValeur.add(new DemandeEvaluee(e.score(), e.joursOuvres()));
        }

        return new ResultatOptimisation(accordees, refusees, scoreService.valeurPlanification(pourValeur));
    }

    private boolean peutEtreAccordee(Demande d, Map<LocalDate, Integer> absents,
            int absentsMax, Set<LocalDate> joursFeries) {
        for (LocalDate jour = d.getDateDebut(); !jour.isAfter(d.getDateFin()); jour = jour.plusDays(1)) {
            if (estJourOuvre(jour, joursFeries) && absents.getOrDefault(jour, 0) + 1 > absentsMax) {
                return false;
            }
        }
        return true;
    }

    private void marquer(Map<LocalDate, Integer> absents, Demande d, Set<LocalDate> joursFeries) {
        for (LocalDate jour = d.getDateDebut(); !jour.isAfter(d.getDateFin()); jour = jour.plusDays(1)) {
            if (estJourOuvre(jour, joursFeries)) {
                absents.merge(jour, 1, Integer::sum);
            }
        }
    }

    private boolean estJourOuvre(LocalDate jour, Set<LocalDate> joursFeries) {
        DayOfWeek j = jour.getDayOfWeek();
        return j != DayOfWeek.SATURDAY && j != DayOfWeek.SUNDAY && !joursFeries.contains(jour);
    }
}