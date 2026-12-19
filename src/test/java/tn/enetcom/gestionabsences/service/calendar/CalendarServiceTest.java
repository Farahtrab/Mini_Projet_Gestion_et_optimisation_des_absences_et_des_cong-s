package tn.enetcom.gestionabsences.service.calendar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import tn.enetcom.gestionabsences.dto.CalendarEventDto;

class CalendarServiceTest {

    private final CalendarService service = CalendrierDeTest.service();

    private CalendarEventDto absence(String prenom, String role) {
        return service.getCalendarEvents(1L, role).stream()
                .filter(e -> e.getTitle().contains(prenom))
                .findFirst().orElseThrow();
    }

    @Test
    void afficheLesAbsencesEtLesJoursFeriesDeLaBase() {
        CalendarEventDto sonia = absence("Sonia", "EMPLOYE");
        assertEquals("✔ Sonia Test - Congé payé", sonia.getTitle());
        assertEquals("2027-08-16", sonia.getStart());
        assertEquals("2027-08-21", sonia.getEnd()); // fin exclusive
        assertEquals(CalendarService.COLOR_PAID_LEAVE, sonia.getColor());
        assertEquals("Fête de la Femme (Férié)", service.getCalendarEvents(2L, "EMPLOYE").get(0).getTitle());
    }

    @ParameterizedTest
    @ValueSource(strings = {"EMPLOYE", "", "inconnu"})
    void unCollegueNePeutPasDevinerLeMotifRG04(String role) {
        assertEquals("✔ Paul Test - Absent", absence("Paul", role).getTitle());
        assertEquals(CalendarService.COLOR_ABSENT, absence("Paul", role).getColor());
        assertEquals("🕒 Léa Test - Absent (en attente)", absence("Léa", role).getTitle());
        assertEquals(CalendarService.COLOR_PENDING, absence("Léa", role).getColor());
    }

    @ParameterizedTest
    @ValueSource(strings = {"MANAGER", "RH"})
    void leManagerEtLesRhVoientLeMotif(String role) {
        assertEquals("✔ Paul Test - Maladie", absence("Paul", role).getTitle());
        assertEquals(CalendarService.COLOR_SICKNESS, absence("Paul", role).getColor());
        assertEquals("🕒 Léa Test - Congé de décès (en attente)", absence("Léa", role).getTitle());
    }

    @Test
    void filtreParEquipe() {
        assertEquals(1, service.getCalendarEvents(2L, "MANAGER").size()); // seulement le jour férié
        assertEquals(5, service.getCalendarEvents(null, "MANAGER").size());
    }

    @Test
    void lesAbsencesSontDesEvenementsSurLaJourneeEntiere() {
        assertTrue(service.getCalendarEvents(1L, "EMPLOYE").stream().allMatch(CalendarEventDto::isAllDay));
    }
}
