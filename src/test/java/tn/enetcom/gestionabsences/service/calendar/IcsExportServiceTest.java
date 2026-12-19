package tn.enetcom.gestionabsences.service.calendar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import tn.enetcom.gestionabsences.dto.CalendarEventDto;

class IcsExportServiceTest {

    private static final Instant GENERE_LE = Instant.parse("2027-08-01T09:30:00Z");

    private final IcsExportService service = new IcsExportService(CalendrierDeTest.service());

    private String genererAvecTitre(String titre) {
        return service.generer(List.of(new CalendarEventDto(7L, titre, "2027-08-16", "2027-08-21",
                CalendarService.COLOR_PAID_LEAVE, false)), GENERE_LE);
    }

    @Test
    void genereUnCalendrierConformeRfc5545() {
        String attendu = String.join("\r\n",
                "BEGIN:VCALENDAR",
                "VERSION:2.0",
                "PRODID:-//ENETCom//Gestion des absences//FR",
                "CALSCALE:GREGORIAN",
                "METHOD:PUBLISH",
                "BEGIN:VEVENT",
                "UID:absence-7@gestionabsences.enetcom.tn",
                "DTSTAMP:20270801T093000Z",
                "DTSTART;VALUE=DATE:20270816",
                "DTEND;VALUE=DATE:20270821",
                "SUMMARY:Sonia - Congé Payé",
                "TRANSP:TRANSPARENT",
                "END:VEVENT",
                "END:VCALENDAR",
                "");
        assertEquals(attendu, genererAvecTitre("✔ Sonia - Congé Payé"));
    }

    @Test
    void masqueLeMotifDeMaladieRG04() {
        String ics = service.exporter(1L);
        assertTrue(ics.contains("SUMMARY:Paul Test - Absent\r\n"));
        assertFalse(ics.contains("Maladie"));
        assertFalse(ics.contains(CalendarService.COLOR_SICKNESS));
    }

    @Test
    void exclutLesDemandesEnAttente() {
        String ics = service.exporter(1L);
        assertFalse(ics.contains("Karim"));
        assertTrue(ics.contains("Sonia"));
    }

    @Test
    void uneAutreEquipeNeRecoitQueLesJoursFeries() {
        String ics = service.exporter(2L);
        assertTrue(ics.contains("UID:ferie-2@"));
        assertFalse(ics.contains("UID:absence-"));
    }

    @Test
    void echappeLesCaracteresSpeciaux() {
        assertTrue(genererAvecTitre("A, B; C\\D\nE").contains("SUMMARY:A\\, B\\; C\\\\D\\nE\r\n"));
    }

    @Test
    void replieLesLignesLonguesSansPerdreDeTexte() {
        String titre = "Équipe é🕒".repeat(20);
        String ics = genererAvecTitre(titre);
        for (String ligne : ics.split("\r\n")) {
            assertTrue(ligne.getBytes(StandardCharsets.UTF_8).length <= 75, ligne);
        }
        assertTrue(ics.replace("\r\n ", "").contains("SUMMARY:" + titre + "\r\n"));
    }

    @Test
    void finAbsenteDonneUnEvenementDUnJour() {
        String ics = service.generer(List.of(new CalendarEventDto(1L, "Férié", "2027-12-31", null,
                CalendarService.COLOR_HOLIDAY, true)), GENERE_LE);
        assertTrue(ics.contains("DTEND;VALUE=DATE:20280101\r\n"));
    }
}
