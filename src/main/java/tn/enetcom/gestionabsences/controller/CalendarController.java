package tn.enetcom.gestionabsences.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import tn.enetcom.gestionabsences.dto.CalendarEventDto;
import tn.enetcom.gestionabsences.service.calendar.CalendarService;

import java.util.List;

@Controller
public class CalendarController {

    private final CalendarService calendarService;

    @Autowired
    public CalendarController(CalendarService calendarService) {
        this.calendarService = calendarService;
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
}
