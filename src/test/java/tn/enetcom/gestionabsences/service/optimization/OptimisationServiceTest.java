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
        e.setAnciennete(anciennete);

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
}