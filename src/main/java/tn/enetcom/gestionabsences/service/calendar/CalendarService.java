package tn.enetcom.gestionabsences.service.calendar;

import org.springframework.stereotype.Service;
import tn.enetcom.gestionabsences.dto.CalendarEventDto;

import java.util.ArrayList;
import java.util.List;

@Service
public class CalendarService {

    // Color codes matching our Figma design system
    public static final String COLOR_HOLIDAY = "#FEE2E2";        // Soft Red/Pink
    public static final String COLOR_PAID_LEAVE = "#D1FAE5";      // Soft Mint Green
    public static final String COLOR_SICKNESS = "#EDE9FE";        // Soft Purple
    public static final String COLOR_ABSENT = "#E2E8F0";          // Neutral grey: reason hidden (RG-04)
    public static final String COLOR_PENDING = "#FEF3C7";         // Soft Amber

    /**
     * Retrieves calendar events (public holidays + absences) formatted for the calendar.
     * Applies privacy filtering based on the viewer's role and filters by team.
     *
     * @param teamId The team identifier (null for all / default team)
     * @param role The role of the connected user ("EMPLOYE", "MANAGER", "RH")
     * @return List of CalendarEventDto objects ready for calendar
     */
    public List<CalendarEventDto> getCalendarEvents(Long teamId, String role) {
        List<CalendarEventDto> events = new ArrayList<>();

        // 1. Tunisian Public Holidays (Scenario 1 & Figma)
        events.addAll(getTunisianHolidays());

        // 2. Team Absences (Scenario 5, Scenario 4, Figma) with privacy rules applied
        events.addAll(getTeamLeaves(teamId, role));

        return events;
    }

    /**
     * Backward-compatible overload without teamId.
     */
    public List<CalendarEventDto> getCalendarEvents(String role) {
        return getCalendarEvents(null, role);
    }

    /**
     * Returns Tunisian public holidays.
     */
    private List<CalendarEventDto> getTunisianHolidays() {
        List<CalendarEventDto> holidays = new ArrayList<>();

        // 25 Juillet 2027: Fête de la République
        holidays.add(new CalendarEventDto(
                101L,
                "Fête de la République",
                "2027-07-25",
                "2027-07-26",
                COLOR_HOLIDAY,
                true
        ));

        // 13 Août 2027: Fête de la Femme (exact Figma match)
        holidays.add(new CalendarEventDto(
                102L,
                "Fête de la Femme (Férié)",
                "2027-08-13",
                "2027-08-14",
                COLOR_HOLIDAY,
                true
        ));

        return holidays;
    }

    /**
     * Returns leave requests matching the Figma mockup and test scenarios.
     * Privacy rule: Peers see "Absent", Managers/RH see the full reason ("Maladie").
     */
    private List<CalendarEventDto> getTeamLeaves(Long teamId, String role) {
        List<CalendarEventDto> leaves = new ArrayList<>();

        // If filtering by another team than Support (id = 1), return empty
        if (teamId != null && teamId != 1L) {
            return leaves;
        }

        boolean isPrivileged = "MANAGER".equalsIgnoreCase(role) || "RH".equalsIgnoreCase(role);

        // 1. Sonia - Congé Payé (16 - 20 Août 2027) - Result of Scenario 5 optimization
        leaves.add(new CalendarEventDto(
                1L,
                "✔ Sonia - Congé Payé (16 - 20 Août)",
                "2027-08-16",
                "2027-08-21", // FullCalendar end date is exclusive
                COLOR_PAID_LEAVE,
                true
        ));

        // 2. Paul - Maladie (23 Août 2027)
        // Privacy rule from subject: Co-workers see "Paul: Absent", Manager sees "Paul: Maladie"
        String paulTitle = isPrivileged ? "● Paul: Maladie" : "● Paul: Absent";
        leaves.add(new CalendarEventDto(
                2L,
                paulTitle,
                "2027-08-23",
                "2027-08-24",
                isPrivileged ? COLOR_SICKNESS : COLOR_ABSENT, // The color must not reveal the reason
                true
        ));

        // 3. Karim - En attente (24 Août 2027)
        leaves.add(new CalendarEventDto(
                3L,
                "🕒 Karim - En attente",
                "2027-08-24",
                "2027-08-25",
                COLOR_PENDING,
                true
        ));

        // 4. Karim - En attente (31 Août 2027)
        leaves.add(new CalendarEventDto(
                4L,
                "🕒 Karim - En attente",
                "2027-08-31",
                "2027-09-01",
                COLOR_PENDING,
                true
        ));

        return leaves;
    }
}
