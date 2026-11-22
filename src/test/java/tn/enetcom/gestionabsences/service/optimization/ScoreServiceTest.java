package tn.enetcom.gestionabsences.service.optimization;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import tn.enetcom.gestionabsences.dto.DemandeEvaluee;

class ScoreServiceTest {

    private final ScoreService service = new ScoreService();

    @Test
    void scoreSonia() {
        assertEquals(8, service.calculerScore(3, false));
    }

    @Test
    void scoreLea() {
        assertEquals(7, service.calculerScore(2, false));
    }

    @Test
    void scoreKarimEtPaul() {
        assertEquals(6, service.calculerScore(6, true));
        assertEquals(1, service.calculerScore(1, true));
    }

    @Test
    void ancienneteLimiteA10() {
        assertEquals(10, service.calculerScore(15, true));
    }

    @Test
    void valeurPlanificationScenario5() {
        assertEquals(40, service.valeurPlanification(List.of(new DemandeEvaluee(8, 5))));
        assertEquals(5, service.valeurPlanification(List.of(new DemandeEvaluee(1, 5))));
    }
}