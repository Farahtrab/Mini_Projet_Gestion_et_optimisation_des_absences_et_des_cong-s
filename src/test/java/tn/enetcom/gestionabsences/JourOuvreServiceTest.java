package tn.enetcom.gestionabsences;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Collections;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import tn.enetcom.gestionabsences.repository.JourFerieRepository;
import tn.enetcom.gestionabsences.service.JourOuvreService;

@ExtendWith(MockitoExtension.class)
class JourOuvreServiceTest {

    @Mock
    private JourFerieRepository jourFerieRepository;

    @InjectMocks
    private JourOuvreService jourOuvreService;

    @Test
    void testerCalculJoursOuvres() {

        when(jourFerieRepository.findByDateBetween(
            LocalDate.of(2027, 8, 9),
            LocalDate.of(2027, 8, 13)
        )).thenReturn(Collections.emptyList());

        int resultat = jourOuvreService.calculerJoursOuvres(
            LocalDate.of(2027, 8, 9),
            LocalDate.of(2027, 8, 13)
        );

        assertEquals(5, resultat);
    }
}
