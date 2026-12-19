package tn.enetcom.gestionabsences.service.optimization;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import tn.enetcom.gestionabsences.dto.ResultatOptimisation;
import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;

class OptimisationServiceTest {

    private final OptimisationService service = new OptimisationService(new ScoreService());

    // Ids : Lea 2, Karim 3, Sonia 4, Paul 5
    private Demande demande(long employeId, int anciennete) {
        Employe e = new Employe();
        e.setId(employeId);
        e.setDateEmbauche(LocalDate.of(2027, 1, 15).minusYears(anciennete));

        Demande d = new Demande();
        d.setEmploye(e);
        d.setDateDebut(LocalDate.of(2027, 8, 16));
        d.setDateFin(LocalDate.of(2027, 8, 20));
        d.setDuree(new BigDecimal("5"));
        return d;
    }

    private List<Demande> quatreDemandesDansLOrdreDArrivee() {
        // Ordre d'arrivee du scenario 5 : Paul, Karim, Lea, Sonia
        return List.of(demande(5, 1), demande(3, 6), demande(2, 2), demande(4, 3));
    }

    @Test
    void scenario5_seuleSoniaEstAccordee() {
        Set<Long> congeAnPasse = Set.of(3L, 5L); // Karim et Paul ont eu un conge en aout 2026

        ResultatOptimisation r = service.optimiserGlouton(
                quatreDemandesDansLOrdreDArrivee(), List.of(), 5, 4, congeAnPasse, Set.of());

        assertEquals(1, r.accordees().size());
        assertEquals(4L, r.accordees().get(0).demande().getEmploye().getId());
        assertEquals(8, r.accordees().get(0).score());
        assertEquals(3, r.refusees().size());
        assertEquals(40, r.valeur());
    }

    @Test
    void equipeAvecDeuxAbsentsPermis_accordeSoniaEtLea() {
        Set<Long> congeAnPasse = Set.of(3L, 5L);

        // Minimum 3 sur 5 : deux absents possibles en meme temps
        ResultatOptimisation r = service.optimiserGlouton(
                quatreDemandesDansLOrdreDArrivee(), List.of(), 5, 3, congeAnPasse, Set.of());

        assertEquals(2, r.accordees().size());
        assertEquals(2, r.refusees().size());
        assertEquals(75, r.valeur()); // 8 x 5 + 7 x 5
    }

    private Demande demandeSurPeriode(long employeId, int anciennete, LocalDate debut, LocalDate fin, int jours) {
        Employe e = new Employe();
        e.setId(employeId);
        e.setDateEmbauche(debut.minusYears(anciennete));

        Demande d = new Demande();
        d.setEmploye(e);
        d.setDateDebut(debut);
        d.setDateFin(fin);
        d.setDuree(new BigDecimal(jours));
        return d;
    }

    @Test
    void ancienneteCalculeeAuDebutDuCongeEtNonAujourdhui() {
        Demande veille = demandeSurPeriode(4, 3, LocalDate.of(2040, 1, 16), LocalDate.of(2040, 1, 20), 5);
        veille.getEmploye().setDateEmbauche(LocalDate.of(2037, 1, 17)); // 3 ans le lendemain du début

        Demande anniversaire = demandeSurPeriode(4, 3, LocalDate.of(2040, 1, 16), LocalDate.of(2040, 1, 20), 5);

        assertEquals(7, service.optimiserGlouton(List.of(veille), List.of(), 5, 4, Set.of(), Set.of())
                .accordees().get(0).score());
        assertEquals(8, service.optimiserGlouton(List.of(anniversaire), List.of(), 5, 4, Set.of(), Set.of())
                .accordees().get(0).score());
    }

    @Test
    void scenario5_fifoSeulPaulEstAccorde() {
        Set<Long> congeAnPasse = Set.of(3L, 5L);

        ResultatOptimisation r = service.optimiserFIFO(
                quatreDemandesDansLOrdreDArrivee(), List.of(), 5, 4, congeAnPasse, Set.of());

        assertEquals(1, r.accordees().size());
        assertEquals(5L, r.accordees().get(0).demande().getEmploye().getId()); // Paul est le premier arrivé
        assertEquals(1, r.accordees().get(0).score());
        assertEquals(3, r.refusees().size());
        assertEquals(5, r.valeur()); // Valeur = 1 x 5 = 5
    }

    @Test
    void scenario5_rechercheLocaleConserveSonia() {
        Set<Long> congeAnPasse = Set.of(3L, 5L);

        ResultatOptimisation r = service.optimiserAvecRechercheLocale(
                quatreDemandesDansLOrdreDArrivee(), List.of(), 5, 4, congeAnPasse, Set.of());

        assertEquals(1, r.accordees().size());
        assertEquals(4L, r.accordees().get(0).demande().getEmploye().getId());
        assertEquals(3, r.refusees().size());
        assertEquals(40, r.valeur());
    }

    @Test
    void rechercheLocale_amelioreGloutonAvecEchangeUnContreUn() {
        // Employe 2 : score 10 (5 + 5), 1 jour (mercredi) -> valeur = 10
        // Employe 3 : score 9 (5 + 4), 5 jours (lundi-vendredi) -> valeur = 45
        Demande courtePrioritaire = demandeSurPeriode(2L, 5, LocalDate.of(2027, 8, 18), LocalDate.of(2027, 8, 18), 1);
        Demande longueRentable = demandeSurPeriode(3L, 4, LocalDate.of(2027, 8, 16), LocalDate.of(2027, 8, 20), 5);
        List<Demande> demandes = List.of(courtePrioritaire, longueRentable);

        ResultatOptimisation glouton = service.optimiserGlouton(demandes, List.of(), 5, 4, Set.of(), Set.of());
        assertEquals(10, glouton.valeur());

        ResultatOptimisation local = service.optimiserAvecRechercheLocale(demandes, List.of(), 5, 4, Set.of(), Set.of());
        assertEquals(1, local.accordees().size());
        assertEquals(3L, local.accordees().get(0).demande().getEmploye().getId());
        assertEquals(1, local.refusees().size());
        assertEquals(45, local.valeur());
    }

    @Test
    void rechercheLocale_amelioreGloutonAvecEchangeUnContreDeux() {
        // Employe 2 : score 9 (5 + 4), mar-jeu (3 j) -> valeur = 27 (bloque lun-mar et jeu-ven)
        // Employe 3 : score 8 (5 + 3), lun-mar (2 j) -> valeur = 16
        // Employe 4 : score 8 (5 + 3), jeu-ven (2 j) -> valeur = 16
        Demande centre = demandeSurPeriode(2L, 4, LocalDate.of(2027, 8, 17), LocalDate.of(2027, 8, 19), 3);
        Demande debutSemaine = demandeSurPeriode(3L, 3, LocalDate.of(2027, 8, 16), LocalDate.of(2027, 8, 17), 2);
        Demande finSemaine = demandeSurPeriode(4L, 3, LocalDate.of(2027, 8, 19), LocalDate.of(2027, 8, 20), 2);
        List<Demande> demandes = List.of(centre, debutSemaine, finSemaine);

        ResultatOptimisation glouton = service.optimiserGlouton(demandes, List.of(), 5, 4, Set.of(), Set.of());
        assertEquals(27, glouton.valeur());

        ResultatOptimisation local = service.optimiserAvecRechercheLocale(demandes, List.of(), 5, 4, Set.of(), Set.of());
        assertEquals(2, local.accordees().size());
        assertEquals(1, local.refusees().size());
        assertEquals(2L, local.refusees().get(0).demande().getEmploye().getId());
        assertEquals(32, local.valeur()); // 16 + 16 = 32 > 27
    }
}