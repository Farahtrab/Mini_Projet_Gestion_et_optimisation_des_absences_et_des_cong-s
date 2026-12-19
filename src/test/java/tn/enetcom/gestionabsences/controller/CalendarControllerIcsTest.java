package tn.enetcom.gestionabsences.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import tn.enetcom.gestionabsences.service.calendar.CalendarService;
import tn.enetcom.gestionabsences.service.calendar.CalendrierDeTest;
import tn.enetcom.gestionabsences.service.calendar.IcsExportService;

class CalendarControllerIcsTest {

    private final CalendarService calendarService = CalendrierDeTest.service();
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
            new CalendarController(calendarService, new IcsExportService(calendarService))).build();

    @Test
    void telechargeLeFichierIcs() throws Exception {
        mockMvc.perform(get("/api/calendar/export.ics").param("teamId", "1"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/calendar;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition", containsString("filename=\"absences.ics\"")))
                .andExpect(content().string(startsWith("BEGIN:VCALENDAR\r\n")))
                .andExpect(content().string(containsString("Congé payé")));
    }

    @Test
    void leRoleDemandeNeRevelePasLeMotifRG04() throws Exception {
        mockMvc.perform(get("/api/calendar/export.ics").param("role", "MANAGER"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Paul Test - Absent")))
                .andExpect(content().string(not(containsString("Maladie"))));
    }
}
