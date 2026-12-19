package tn.enetcom.gestionabsences.service.calendar;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.stereotype.Service;

import tn.enetcom.gestionabsences.dto.CalendarEventDto;

/**
 * Export du calendrier d'équipe au format iCalendar (RFC 5545).
 *
 * RG-04 : un fichier .ics peut être transféré hors de l'application. Il est donc
 * toujours généré avec la vue « collègue » (« Absent »), même pour un manager,
 * et ne contient ni couleur ni catégorie qui permettrait de deviner le motif.
 */
@Service
public class IcsExportService {

    private static final String CRLF = "\r\n";
    private static final int MAX_OCTETS_PAR_LIGNE = 75;
    private static final DateTimeFormatter DATE = DateTimeFormatter.BASIC_ISO_DATE;
    private static final DateTimeFormatter HORODATAGE =
            DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);

    private final CalendarService calendarService;

    public IcsExportService(CalendarService calendarService) {
        this.calendarService = calendarService;
    }

    /**
     * @param teamId identifiant de l'équipe (null pour l'équipe par défaut)
     * @return le contenu du fichier .ics : jours fériés et absences approuvées
     */
    public String exporter(Long teamId) {
        return generer(calendarService.getCalendarEvents(teamId, "EMPLOYE"), Instant.now());
    }

    String generer(List<CalendarEventDto> evenements, Instant genereLe) {
        StringBuilder ics = new StringBuilder();
        ligne(ics, "BEGIN:VCALENDAR");
        ligne(ics, "VERSION:2.0");
        ligne(ics, "PRODID:-//ENETCom//Gestion des absences//FR");
        ligne(ics, "CALSCALE:GREGORIAN");
        ligne(ics, "METHOD:PUBLISH");
        for (CalendarEventDto evenement : evenements) {
            // Une demande en attente n'est pas encore une absence : elle n'est pas exportée.
            if (!CalendarService.COLOR_PENDING.equals(evenement.getColor())) {
                ajouterEvenement(ics, evenement, genereLe);
            }
        }
        ligne(ics, "END:VCALENDAR");
        return ics.toString();
    }

    private void ajouterEvenement(StringBuilder ics, CalendarEventDto evenement, Instant genereLe) {
        boolean ferie = CalendarService.COLOR_HOLIDAY.equals(evenement.getColor());
        LocalDate debut = LocalDate.parse(evenement.getStart());
        // La date de fin est exclusive, comme dans FullCalendar.
        LocalDate fin = evenement.getEnd() == null ? debut.plusDays(1) : LocalDate.parse(evenement.getEnd());

        ligne(ics, "BEGIN:VEVENT");
        // UID stable : un nouvel import met à jour l'événement au lieu de le dupliquer.
        ligne(ics, "UID:" + (ferie ? "ferie-" : "absence-") + evenement.getId() + "@gestionabsences.enetcom.tn");
        ligne(ics, "DTSTAMP:" + HORODATAGE.format(genereLe));
        ligne(ics, "DTSTART;VALUE=DATE:" + DATE.format(debut));
        ligne(ics, "DTEND;VALUE=DATE:" + DATE.format(fin));
        ligne(ics, "SUMMARY:" + echapper(sansPictogramme(evenement.getTitle())));
        ligne(ics, "TRANSP:TRANSPARENT");
        ligne(ics, "END:VEVENT");
    }

    /** Retire les pictogrammes d'affichage (✔, ●...) placés devant le titre. */
    private static String sansPictogramme(String titre) {
        return titre.replaceFirst("^[^\\p{L}\\p{N}]+", "");
    }

    private static String echapper(String texte) {
        return texte.replace("\\", "\\\\")
                .replace(";", "\\;")
                .replace(",", "\\,")
                .replaceAll("\\r\\n|\\r|\\n", "\\\\n");
    }

    /** Écrit une ligne en la repliant à 75 octets UTF-8 sans couper un caractère. */
    private static void ligne(StringBuilder ics, String contenu) {
        int octets = 0;
        for (int i = 0; i < contenu.length();) {
            int codePoint = contenu.codePointAt(i);
            String caractere = Character.toString(codePoint);
            int taille = caractere.getBytes(StandardCharsets.UTF_8).length;
            if (octets + taille > MAX_OCTETS_PAR_LIGNE) {
                ics.append(CRLF).append(' ');
                octets = 1;
            }
            ics.append(caractere);
            octets += taille;
            i += Character.charCount(codePoint);
        }
        ics.append(CRLF);
    }
}
