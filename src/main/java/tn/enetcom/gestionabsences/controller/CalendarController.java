package tn.enetcom.gestionabsences.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import tn.enetcom.gestionabsences.dto.CalendarEventDto;
import tn.enetcom.gestionabsences.dto.EquipeOptionDto;
import tn.enetcom.gestionabsences.service.auth.AccesDemandes;
import tn.enetcom.gestionabsences.service.calendar.CalendarService;
import tn.enetcom.gestionabsences.service.calendar.IcsExportService;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Controller
public class CalendarController {

    private final CalendarService calendarService;
    private final IcsExportService icsExportService;
    private final AccesDemandes acces;

    public CalendarController(CalendarService calendarService, IcsExportService icsExportService) {
        this(calendarService, icsExportService, null);
    }

    @Autowired
    public CalendarController(CalendarService calendarService, IcsExportService icsExportService,
            AccesDemandes acces) {
        this.calendarService = calendarService;
        this.icsExportService = icsExportService;
        this.acces = acces;
    }

    /**
     * Serves the main team calendar web page.
     * Accessible at: http://localhost:8080/calendar
     */
    @GetMapping("/calendar")
    public String showCalendarPage() {
        return "forward:/pages/calendrier-equipe.html";
    }

    /**
     * Serves the standalone FullCalendar page (from Sprint 2).
     * Accessible at: http://localhost:8080/fullcalendar
     */
    @GetMapping("/fullcalendar")
    public String showFullCalendarPage() {
        return "forward:/calendar.html";
    }

    /**
     * REST API endpoint consumed by the calendar JavaScript library.
     * Returns the list of leave events and public holidays as JSON.
     * 
     * RG-04: the viewer is the connected account. Only the team manager and HR see sensitive reasons;
     * "role=EMPLOYE" lets them preview what a colleague sees, but no parameter can grant more rights.
     * An employee or a manager only gets their own team, HR can pick any team.
     *
     * Example: GET /api/calendar/events?teamId=1&role=EMPLOYE
     */
    @GetMapping("/api/calendar/events")
    @ResponseBody
    public List<CalendarEventDto> getCalendarEvents(
            @RequestParam(name = "teamId", required = false) Long teamId,
            @RequestParam(name = "role", required = false) String role,
            Authentication compte) {
        String roleReel = compte == null ? "EMPLOYE"
                : AccesDemandes.estRh(compte) ? "RH"
                : AccesDemandes.aLeRole(compte, "ROLE_MANAGER") ? "MANAGER" : "EMPLOYE";
        return calendarService.getCalendarEvents(equipeVisible(teamId, compte),
                "EMPLOYE".equalsIgnoreCase(role) ? "EMPLOYE" : roleReel);
    }

    /** Teams offered in the calendar filter. */
    @GetMapping("/api/calendar/equipes")
    @ResponseBody
    public List<EquipeOptionDto> getEquipes(Authentication compte) {
        Long equipe = equipeVisible(null, compte);
        return calendarService.getEquipes().stream()
                .filter(option -> equipe == null || equipe.equals(option.id()))
                .toList();
    }

    private Long equipeVisible(Long teamId, Authentication compte) {
        return acces == null || compte == null || AccesDemandes.estRh(compte) ? teamId : acces.equipeDe(compte);
    }

    /**
     * Downloads the team calendar as an iCalendar (.ics) file.
     * No role parameter: the export always hides sensitive reasons (RG-04).
     *
     * Example: GET /api/calendar/export.ics?teamId=1
     */
    @GetMapping("/api/calendar/export.ics")
    public ResponseEntity<byte[]> exportIcs(@RequestParam(name = "teamId", required = false) Long teamId,
            Authentication compte) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, "text/calendar;charset=UTF-8")
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"absences.ics\"")
                .body(icsExportService.exporter(equipeVisible(teamId, compte)).getBytes(StandardCharsets.UTF_8));
    }
}
