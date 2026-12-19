package tn.enetcom.gestionabsences.service.statistiques;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import org.junit.jupiter.api.Test;

import tn.enetcom.gestionabsences.dto.StatistiquesMois;
import tn.enetcom.gestionabsences.entity.Demande;
import tn.enetcom.gestionabsences.entity.enums.TypeAbsence;
import tn.enetcom.gestionabsences.repository.JourFerieRepository;
import tn.enetcom.gestionabsences.service.JourOuvreService;

class StatistiquesServiceTest {

    // Si ton enum TypeAbsence utilise d'autres noms, change ces deux lignes
    private static final TypeAbsence PAYE = TypeAbsence.CONGE_PAYE;
    private static final TypeAbsence MALADIE = TypeAbsence.MALADIE;

    // Le repository simule renvoie une liste vide : aucun jour ferie en juillet 2027
    // (le 25 juillet 2027 est un dimanche, il ne change rien)
    private final JourOuvreService jourOuvreService = new JourOuvreService(mock(JourFerieRepository.class));
    private final StatistiquesService service = new StatistiquesService(jourOuvreService, null, null, null);

    private Demande demande(TypeAbsence type, LocalDate debut, LocalDate fin) {
        Demande d = new Demande();
        d.setType(type);
        d.setDateDebut(debut);
        d.setDateFin(fin);
        return d;
    }

    @Test
    void scenario6_juillet2027() {
        List<Demande> approuvees = List.of(
                demande(PAYE, LocalDate.of(2027, 7, 26), LocalDate.of(2027, 7, 30)),   // Karim : 5 jours
                demande(PAYE, LocalDate.of(2027, 7, 28), LocalDate.of(2027, 8, 2)),    // Sonia : 3 jours en juillet
                demande(MALADIE, LocalDate.of(2027, 7, 5), LocalDate.of(2027, 7, 7))); // Paul : 3 jours

        StatistiquesMois s = service.calculerMois(approuvees, 5, YearMonth.of(2027, 7));

        assertEquals(8, s.joursParType().get(PAYE));
        assertEquals(3, s.joursParType().get(MALADIE));
        assertEquals(11, s.totalJoursAbsence());
        assertEquals(22, s.joursOuvresDuMois());
        assertEquals(10.0, s.tauxAbsenteisme(), 0.001);
    }
}