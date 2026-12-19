package tn.enetcom.gestionabsences.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import tn.enetcom.gestionabsences.dto.CalendarEventDto;
import tn.enetcom.gestionabsences.dto.EquipeOptionDto;
import tn.enetcom.gestionabsences.service.calendar.CalendarService;
import tn.enetcom.gestionabsences.service.calendar.IcsExportService;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Controller
public class CalendarController {

    private final CalendarService calendarService;
    private final IcsExportService icsExportService;

    @Autowired
    public CalendarController(CalendarService calendarService, IcsExportService icsExportService) {
        this.calendarService = calendarService;
        this.icsExportService = icsExportService;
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
     * Example: GET /api/calendar/events?teamId=1&role=EMPLOYE
     * Example: GET /api/calendar/events?role=MANAGER
     */
    @GetMapping("/api/calendar/events")
    @ResponseBody
    public List<CalendarEventDto> getCalendarEvents(
            @RequestParam(name = "teamId", required = false) Long teamId,
            @RequestParam(name = "role", defaultValue = "EMPLOYE") String role) {
        return calendarService.getCalendarEvents(teamId, role);
    }

    /** Teams offered in the calendar filter. */
    @GetMapping("/api/calendar/equipes")
    @ResponseBody
    public List<EquipeOptionDto> getEquipes() {
        return calendarService.getEquipes();
    }

    /**
     * Downloads the team calendar as an iCalendar (.ics) file.
     * No role parameter: the export always hides sensitive reasons (RG-04).
     *
     * Example: GET /api/calendar/export.ics?teamId=1
     */
    @GetMapping("/api/calendar/export.ics")
    public ResponseEntity<byte[]> exportIcs(@RequestParam(name = "teamId", required = false) Long teamId) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, "text/calendar;charset=UTF-8")
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"absences.ics\"")
                .body(icsExportService.exporter(teamId).getBytes(StandardCharsets.UTF_8));
    }
}
