package tn.enetcom.gestionabsences.service.optimization;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import tn.enetcom.gestionabsences.dto.ComparaisonOptimisation;
import tn.enetcom.gestionabsences.dto.ResultatOptimisation;
import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.Employe;

class ComparaisonOptimisationTest {

    private final OptimisationService service = new OptimisationService(new ScoreService());

    // Ids : Lea 2, Karim 3, Sonia 4, Paul 5
    private Demande demande(long employeId, int anciennete, int minuteArrivee) {
        Employe e = new Employe();
        e.setId(employeId);
        e.setDateEmbauche(LocalDate.of(2027, 1, 15).minusYears(anciennete));

        Demande d = new Demande();
        d.setEmploye(e);
        d.setDateDebut(LocalDate.of(2027, 8, 16));
        d.setDateFin(LocalDate.of(2027, 8, 20));
        d.setDuree(new BigDecimal("5"));
        d.setDateCreation(LocalDateTime.of(2027, 8, 1, 9, minuteArrivee));
        return d;
    }

    // Arrivee : Paul (9h00), Karim (9h01), Lea (9h02), Sonia (9h03).
    // La liste est donnee dans le desordre pour prouver que le tri se fait sur la date de creation.
    private List<Demande> quatreDemandes() {
        return List.of(demande(4, 3, 3), demande(5, 1, 0), demande(2, 2, 2), demande(3, 6, 1));
    }

    private final Set<Long> congeAnPasse = Set.of(3L, 5L); // Karim et Paul

    @Test
    void ordreArrivee_seulPaulEstAccorde_valeur5() {
        ResultatOptimisation r = service.traiterParOrdreArrivee(
                quatreDemandes(), List.of(), 5, 4, congeAnPasse, Set.of());

        assertEquals(1, r.accordees().size());
        assertEquals(5L, r.accordees().get(0).demande().getEmploye().getId());
        assertEquals(3, r.refusees().size());
        assertEquals(5, r.valeur());
    }

    @Test
    void comparaisonScenario5_40ContreCinq() {
        ComparaisonOptimisation c = service.comparer(
                quatreDemandes(), List.of(), 5, 4, congeAnPasse, Set.of());

        assertEquals(40, c.optimise().valeur());
        assertEquals(5, c.ordreArrivee().valeur());
        assertEquals(4L, c.optimise().accordees().get(0).demande().getEmploye().getId());
        assertEquals(5L, c.ordreArrivee().accordees().get(0).demande().getEmploye().getId());
    }
}