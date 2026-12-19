package tn.enetcom.gestionabsences.service.calendar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import tn.enetcom.gestionabsences.dto.CalendarEventDto;

class CalendarServiceTest {

    private final CalendarService service = new CalendarService();

    private CalendarEventDto absenceDePaul(String role) {
        return service.getCalendarEvents(1L, role).stream()
                .filter(e -> e.getTitle().contains("Paul"))
                .findFirst().orElseThrow();
    }

    @Test
    void unCollegueNePeutPasDevinerLaMaladieRG04() {
        assertEquals("● Paul: Absent", absenceDePaul("EMPLOYE").getTitle());
        assertTrue(service.getCalendarEvents(1L, "EMPLOYE").stream()
                .noneMatch(e -> CalendarService.COLOR_SICKNESS.equals(e.getColor())));
    }

    @ParameterizedTest
    @ValueSource(strings = {"MANAGER", "RH"})
    void leManagerEtLesRhVoientLaMaladie(String role) {
        assertEquals("● Paul: Maladie", absenceDePaul(role).getTitle());
        assertEquals(CalendarService.COLOR_SICKNESS, absenceDePaul(role).getColor());
    }

    @Test
    void lesAbsencesSontDesEvenementsSurLaJourneeEntiere() {
        assertTrue(service.getCalendarEvents(1L, "EMPLOYE").stream().allMatch(CalendarEventDto::isAllDay));
    }
}
