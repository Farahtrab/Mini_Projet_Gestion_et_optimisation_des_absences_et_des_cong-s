package tn.enetcom.gestionabsences.service.optimization;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;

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

    /**
     * Algorithme glouton : on trie les demandes par score decroissant,
     * puis on accorde chacune tant que l'effectif minimal reste respecte.
     *
     * @param demandes                 demandes en attente d'une equipe
     * @param dejaApprouvees           absences deja approuvees de cette equipe
     * @param effectifEquipe           nombre total de membres de l'equipe
     * @param effectifMinimal          nombre minimal de presents chaque jour
     * @param employesAvecCongeAnPasse ids des employes ayant eu un conge le meme
     *                                 mois l'an dernier (rotation = 0)
     * @param joursFeries              jours feries (ne comptent pas)
     */
    public ResultatOptimisation optimiserGlouton(
            List<Demande> demandes,
            List<Demande> dejaApprouvees,
            int effectifEquipe,
            int effectifMinimal,
            Set<Long> employesAvecCongeAnPasse,
            Set<LocalDate> joursFeries) {

        int absentsMax = effectifEquipe - effectifMinimal;

        // Nombre d'absents par jour, au depart avec les absences deja approuvees
        Map<LocalDate, Integer> absents = new HashMap<>();
        for (Demande d : dejaApprouvees) {
            marquer(absents, d, joursFeries);
        }

        // Calculer le score de chaque demande
        List<DemandeScoree> evaluees = new ArrayList<>();
        for (Demande d : demandes) {
            boolean congeAnPasse = employesAvecCongeAnPasse.contains(d.getEmploye().getId());
            int score = scoreService.calculerScore(d.getEmploye().getAnciennete(), congeAnPasse);
            evaluees.add(new DemandeScoree(d, score, d.getDuree().intValue()));
        }

        // Trier par score decroissant (le tri conserve l'ordre d'arrivee en cas d'egalite)
        evaluees.sort((a, b) -> Integer.compare(b.score(), a.score()));

        List<DemandeScoree> accordees = new ArrayList<>();
        List<DemandeScoree> refusees = new ArrayList<>();

        for (DemandeScoree e : evaluees) {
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
        int valeur = scoreService.valeurPlanification(pourValeur);

        return new ResultatOptimisation(accordees, refusees, valeur);
    }

    /**
     * Algorithme FIFO (Premier arrive, premier servi) pour comparaison :
     * on evalue les demandes dans l'ordre de depot (dateCreation croissante),
     * puis on accorde chacune tant que l'effectif minimal reste respecte.
     */
    public ResultatOptimisation optimiserFIFO(
            List<Demande> demandes,
            List<Demande> dejaApprouvees,
            int effectifEquipe,
            int effectifMinimal,
            Set<Long> employesAvecCongeAnPasse,
            Set<LocalDate> joursFeries) {

        int absentsMax = effectifEquipe - effectifMinimal;

        Map<LocalDate, Integer> absents = new HashMap<>();
        for (Demande d : dejaApprouvees) {
            marquer(absents, d, joursFeries);
        }

        List<DemandeScoree> evaluees = new ArrayList<>();
        for (Demande d : demandes) {
            boolean congeAnPasse = employesAvecCongeAnPasse.contains(d.getEmploye().getId());
            int score = scoreService.calculerScore(d.getEmploye().getAnciennete(), congeAnPasse);
            evaluees.add(new DemandeScoree(d, score, d.getDuree().intValue()));
        }

        // Si dateCreation est present, trier par date de depot croissante (FIFO)
        evaluees.sort((a, b) -> {
            if (a.demande().getDateCreation() != null && b.demande().getDateCreation() != null) {
                return a.demande().getDateCreation().compareTo(b.demande().getDateCreation());
            }
            return 0;
        });

        List<DemandeScoree> accordees = new ArrayList<>();
        List<DemandeScoree> refusees = new ArrayList<>();

        for (DemandeScoree e : evaluees) {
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
        int valeur = scoreService.valeurPlanification(pourValeur);

        return new ResultatOptimisation(accordees, refusees, valeur);
    }

    /** Vrai si, chaque jour ouvre de la demande, un absent de plus reste dans la limite. */
    private boolean peutEtreAccordee(Demande d, Map<LocalDate, Integer> absents,
            int absentsMax, Set<LocalDate> joursFeries) {
        for (LocalDate jour = d.getDateDebut(); !jour.isAfter(d.getDateFin()); jour = jour.plusDays(1)) {
            if (estJourOuvre(jour, joursFeries) && absents.getOrDefault(jour, 0) + 1 > absentsMax) {
                return false;
            }
        }
        return true;
    }

    /** Ajoute un absent sur chaque jour ouvre de la demande. */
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