package tn.enetcom.gestionabsences.service.optimization;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Period;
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

    private static final Comparator<DemandeScoree> ORDRE_ARRIVEE = (a, b) -> {
        if (a.demande().getDateCreation() != null && b.demande().getDateCreation() != null) {
            return a.demande().getDateCreation().compareTo(b.demande().getDateCreation());
        }
        return 0;
    };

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

        return evaluerSelonOrdre(
                demandes,
                dejaApprouvees,
                effectifEquipe,
                effectifMinimal,
                employesAvecCongeAnPasse,
                joursFeries,
                Comparator.comparingInt(DemandeScoree::score).reversed());
    }

    /**
     * Pipeline complet (M5) : part de l'algorithme Glouton, puis applique la
     * recherche locale pour ameliorer la valeur totale de la planification.
     */
    public ResultatOptimisation optimiserAvecRechercheLocale(
            List<Demande> demandes,
            List<Demande> dejaApprouvees,
            int effectifEquipe,
            int effectifMinimal,
            Set<Long> employesAvecCongeAnPasse,
            Set<LocalDate> joursFeries) {

        ResultatOptimisation glouton = optimiserGlouton(
                demandes, dejaApprouvees, effectifEquipe, effectifMinimal,
                employesAvecCongeAnPasse, joursFeries);

        return rechercheLocale(glouton, dejaApprouvees, effectifEquipe, effectifMinimal, joursFeries);
    }

    /**
     * Recherche locale par voisinage (echanges 1 accordee contre 1 ou plusieurs refusees) :
     * itere jusqu'a l'optimum local tant qu'un remplacement augmente la valeur totale
     * de la planification tout en respectant strictement l'effectif minimal.
     */
    public ResultatOptimisation rechercheLocale(
            ResultatOptimisation initial,
            List<Demande> dejaApprouvees,
            int effectifEquipe,
            int effectifMinimal,
            Set<LocalDate> joursFeries) {

        int absentsMax = effectifEquipe - effectifMinimal;
        List<DemandeScoree> meilleuresAccordees = new ArrayList<>(initial.accordees());
        List<DemandeScoree> meilleuresRefusees = new ArrayList<>(initial.refusees());
        int meilleureValeur = initial.valeur();

        boolean ameliore = true;
        while (ameliore) {
            ameliore = false;

            List<DemandeScoree> candidatAccordees = null;
            List<DemandeScoree> candidatRefusees = null;
            int candidatValeur = meilleureValeur;

            for (int i = 0; i < meilleuresAccordees.size(); i++) {
                DemandeScoree retiree = meilleuresAccordees.get(i);

                List<DemandeScoree> baseAccordees = new ArrayList<>(meilleuresAccordees);
                baseAccordees.remove(i);
                Map<LocalDate, Integer> baseAbsents = initialiserAbsents(dejaApprouvees, baseAccordees, joursFeries);

                for (int j = 0; j < meilleuresRefusees.size(); j++) {
                    DemandeScoree entrante = meilleuresRefusees.get(j);
                    if (!peutEtreAccordee(entrante.demande(), baseAbsents, absentsMax, joursFeries)) {
                        continue;
                    }

                    Map<LocalDate, Integer> essaiAbsents = new HashMap<>(baseAbsents);
                    marquer(essaiAbsents, entrante.demande(), joursFeries);

                    List<DemandeScoree> essaiAccordees = new ArrayList<>(baseAccordees);
                    essaiAccordees.add(entrante);

                    List<DemandeScoree> autresRefusees = new ArrayList<>();
                    for (int k = 0; k < meilleuresRefusees.size(); k++) {
                        if (k != j) {
                            autresRefusees.add(meilleuresRefusees.get(k));
                        }
                    }
                    autresRefusees.sort(Comparator
                            .comparingInt((DemandeScoree d) -> scoreService.valeurDemande(d.score(), d.joursOuvres()))
                            .reversed()
                            .thenComparing(Comparator.comparingInt(DemandeScoree::score).reversed()));

                    List<DemandeScoree> essaiRefusees = new ArrayList<>();
                    essaiRefusees.add(retiree);
                    for (DemandeScoree autre : autresRefusees) {
                        if (peutEtreAccordee(autre.demande(), essaiAbsents, absentsMax, joursFeries)) {
                            marquer(essaiAbsents, autre.demande(), joursFeries);
                            essaiAccordees.add(autre);
                        } else {
                            essaiRefusees.add(autre);
                        }
                    }

                    int essaiValeur = calculerValeur(essaiAccordees);
                    if (essaiValeur > candidatValeur) {
                        candidatValeur = essaiValeur;
                        candidatAccordees = essaiAccordees;
                        candidatRefusees = essaiRefusees;
                        ameliore = true;
                    }
                }
            }

            if (ameliore) {
                meilleuresAccordees = candidatAccordees;
                meilleuresRefusees = candidatRefusees;
                meilleureValeur = candidatValeur;
            }
        }

        return new ResultatOptimisation(meilleuresAccordees, meilleuresRefusees, meilleureValeur);
    }

    /**
     * Ordre d'arrivee (FIFO) : meme regle d'effectif minimal, mais sans tri par score.
     */
    public ResultatOptimisation traiterParOrdreArrivee(
            List<Demande> demandes,
            List<Demande> dejaApprouvees,
            int effectifEquipe,
            int effectifMinimal,
            Set<Long> employesAvecCongeAnPasse,
            Set<LocalDate> joursFeries) {

        return evaluerSelonOrdre(
                demandes,
                dejaApprouvees,
                effectifEquipe,
                effectifMinimal,
                employesAvecCongeAnPasse,
                joursFeries,
                ORDRE_ARRIVEE);
    }

    /** Alias conserve pour compatibilite interne : delegue a traiterParOrdreArrivee. */
    public ResultatOptimisation optimiserFIFO(
            List<Demande> demandes,
            List<Demande> dejaApprouvees,
            int effectifEquipe,
            int effectifMinimal,
            Set<Long> employesAvecCongeAnPasse,
            Set<LocalDate> joursFeries) {

        return traiterParOrdreArrivee(
                demandes, dejaApprouvees, effectifEquipe, effectifMinimal,
                employesAvecCongeAnPasse, joursFeries);
    }

    /** Les deux methodes cote a cote (Glouton + Recherche locale vs Ordre d'arrivee), pour comparaison. */
    public ComparaisonOptimisation comparer(
            List<Demande> demandes,
            List<Demande> dejaApprouvees,
            int effectifEquipe,
            int effectifMinimal,
            Set<Long> employesAvecCongeAnPasse,
            Set<LocalDate> joursFeries) {

        return new ComparaisonOptimisation(
                optimiserAvecRechercheLocale(demandes, dejaApprouvees, effectifEquipe, effectifMinimal,
                        employesAvecCongeAnPasse, joursFeries),
                traiterParOrdreArrivee(demandes, dejaApprouvees, effectifEquipe, effectifMinimal,
                        employesAvecCongeAnPasse, joursFeries));
    }

    /** Ancienneté au premier jour du congé : le score ne dépend pas du jour où l'on lance l'optimisation. */
    private static int ancienneteAuDebut(Demande d) {
        LocalDate embauche = d.getEmploye().getDateEmbauche();
        return embauche == null ? 0 : Math.max(0, Period.between(embauche, d.getDateDebut()).getYears());
    }

    private ResultatOptimisation evaluerSelonOrdre(
            List<Demande> demandes,
            List<Demande> dejaApprouvees,
            int effectifEquipe,
            int effectifMinimal,
            Set<Long> employesAvecCongeAnPasse,
            Set<LocalDate> joursFeries,
            Comparator<DemandeScoree> ordre) {

        int absentsMax = effectifEquipe - effectifMinimal;
        Map<LocalDate, Integer> absents = initialiserAbsents(dejaApprouvees, List.of(), joursFeries);

        List<DemandeScoree> evaluees = new ArrayList<>();
        for (Demande d : demandes) {
            boolean congeAnPasse = employesAvecCongeAnPasse.contains(d.getEmploye().getId());
            int score = scoreService.calculerScore(ancienneteAuDebut(d), congeAnPasse);
            evaluees.add(new DemandeScoree(d, score, d.getDuree().intValue()));
        }

        evaluees.sort(ordre);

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

        return new ResultatOptimisation(accordees, refusees, calculerValeur(accordees));
    }

    private Map<LocalDate, Integer> initialiserAbsents(
            List<Demande> dejaApprouvees,
            List<DemandeScoree> accordees,
            Set<LocalDate> joursFeries) {
        Map<LocalDate, Integer> absents = new HashMap<>();
        for (Demande d : dejaApprouvees) {
            marquer(absents, d, joursFeries);
        }
        for (DemandeScoree s : accordees) {
            marquer(absents, s.demande(), joursFeries);
        }
        return absents;
    }

    private int calculerValeur(List<DemandeScoree> accordees) {
        List<DemandeEvaluee> pourValeur = new ArrayList<>(accordees.size());
        for (DemandeScoree e : accordees) {
            pourValeur.add(new DemandeEvaluee(e.score(), e.joursOuvres()));
        }
        return scoreService.valeurPlanification(pourValeur);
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
