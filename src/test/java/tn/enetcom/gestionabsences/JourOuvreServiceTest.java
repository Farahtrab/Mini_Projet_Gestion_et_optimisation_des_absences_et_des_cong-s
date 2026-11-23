package tn.enetcom.gestionabsences;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import tn.enetcom.gestionabsences.entity.JourFerie;
import tn.enetcom.gestionabsences.repository.JourFerieRepository;
import tn.enetcom.gestionabsences.service.JourOuvreService;

// Tests unitaires du calcul des jours ouvrés
@ExtendWith(MockitoExtension.class)
class JourOuvreServiceTest {

    @Mock
    private JourFerieRepository jourFerieRepository;

    @InjectMocks
    private JourOuvreService jourOuvreService;

    // 1. Scénario officiel de Léa : du 9 au 13 août 2027 avec le 13 août férié (4
    // jours)
    @Test

    @DisplayName("Scénario 2 (Léa) : 9 au 13 août 2027 = 4 jours (13 août férié)")
    void testLea_Du9Au13Aout2027_AvecFerie_DevraitRetourner4Jours() {
        LocalDate debut = LocalDate.of(2027, 8, 9);
        LocalDate fin = LocalDate.of(2027, 8, 13);
        JourFerie feteFemme = new JourFerie(LocalDate.of(2027, 8, 13), "Fête de la Femme");

        when(jourFerieRepository.findByDateBetween(debut, fin))
                .thenReturn(List.of(feteFemme));

        int resultat = jourOuvreService.calculerJoursOuvres(debut, fin);
        assertEquals(4, resultat);
    }

    // 2. Scénario officiel de Karim : du 6 au 10 août 2027 (3 jours, week-end
    // exclu)
    @Test
    @DisplayName("Scénario 2 (Karim) : 6 au 10 août 2027 = 3 jours (week-end exclu)")
    void testKarim_Du6Au10Aout2027_ExcluantWeekend_DevraitRetourner3Jours() {
        LocalDate debut = LocalDate.of(2027, 8, 6); // Vendredi
        LocalDate fin = LocalDate.of(2027, 8, 10); // Mardi

        when(jourFerieRepository.findByDateBetween(debut, fin))
                .thenReturn(Collections.emptyList());

        int resultat = jourOuvreService.calculerJoursOuvres(debut, fin);
        assertEquals(3, resultat);
    }

    // 3. Cas d'un seul jour ouvré (mardi)
    @Test
    @DisplayName("Cas limite : un seul jour ouvré = 1 jour")
    void testUnSeulJour_Ouvre_DevraitRetourner1Jour() {
        LocalDate date = LocalDate.of(2027, 8, 10); // Mardi

        when(jourFerieRepository.findByDateBetween(date, date))
                .thenReturn(Collections.emptyList());

        int resultat = jourOuvreService.calculerJoursOuvres(date, date);
        assertEquals(1, resultat);
    }

    // 4. Cas d'un seul jour en week-end (dimanche)
    @Test
    @DisplayName("Cas limite : un dimanche seul = 0 jour")
    void testUnSeulJour_Weekend_DevraitRetourner0Jour() {
        LocalDate dimanche = LocalDate.of(2027, 8, 8);

        when(jourFerieRepository.findByDateBetween(dimanche, dimanche))
                .thenReturn(Collections.emptyList());

        int resultat = jourOuvreService.calculerJoursOuvres(dimanche, dimanche);
        assertEquals(0, resultat);
    }

    // 5. Cas débutant un week-end : samedi au mardi (2 jours)
    @Test
    @DisplayName("Cas particulier : début un week-end (samedi au mardi) = 2 jours")
    void testDebutWeekend_DuSamediAuMardi_DevraitRetourner2Jours() {
        LocalDate samedi = LocalDate.of(2027, 8, 7);
        LocalDate mardi = LocalDate.of(2027, 8, 10);

        when(jourFerieRepository.findByDateBetween(samedi, mardi))
                .thenReturn(Collections.emptyList());

        int resultat = jourOuvreService.calculerJoursOuvres(samedi, mardi);
        assertEquals(2, resultat);
    }

    // 6. Cas de mois à cheval : du 29 juillet au 3 août 2027 (4 jours ouvrés)
    @Test
    @DisplayName("Cas particulier : mois à cheval (29 juillet au 3 août 2027) = 4 jours")
    void testMoisACheval_FinJuilletDebutAout_DevraitRetourner4Jours() {
        LocalDate debut = LocalDate.of(2027, 7, 29); // Jeudi
        LocalDate fin = LocalDate.of(2027, 8, 3); // Mardi

        when(jourFerieRepository.findByDateBetween(debut, fin))
                .thenReturn(Collections.emptyList());

        int resultat = jourOuvreService.calculerJoursOuvres(debut, fin);
        assertEquals(4, resultat);
    }

    // 7. Cas d'erreur : date de fin antérieure à la date de début
    @Test
    @DisplayName("Sécurité : date fin avant date début lève une exception")
    void testDateFinAvantDateDebut_DevraitLeverException() {
        LocalDate debut = LocalDate.of(2027, 8, 10);
        LocalDate fin = LocalDate.of(2027, 8, 6);

        assertThrows(IllegalArgumentException.class, () -> jourOuvreService.calculerJoursOuvres(debut, fin));
    }

    // 8. Cas d'erreur : dates nulles
    @Test
    @DisplayName("Sécurité : date nulle lève une exception")
    void testDatesNulles_DevraitLeverException() {
        assertThrows(IllegalArgumentException.class, () -> jourOuvreService.calculerJoursOuvres(null, LocalDate.now()));
    }
}
// pour lancer les tests unitaires .\mvnw.cmd test -Dtest=JourOuvreServiceTest