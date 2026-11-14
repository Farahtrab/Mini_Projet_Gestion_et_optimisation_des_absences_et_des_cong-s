package tn.enetcom.gestionabsences.dto;

public class CalendarEventDto {

    private Long id;
    private String title;
    private String start;
    private String end;
    private String color;
    private boolean allDay;

    // Default constructor (required for JSON serialization)
    public CalendarEventDto() {
    }

    // Full constructor for easy instantiation
    public CalendarEventDto(Long id, String title, String start, String end, String color, boolean allDay) {
        this.id = id;
        this.title = title;
        this.start = start;
        this.end = end;
        this.color = color;
        this.allDay = allDay;
    }

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getStart() {
        return start;
    }

    public void setStart(String start) {
        this.start = start;
    }

    public String getEnd() {
        return end;
    }

    public void setEnd(String end) {
        this.end = end;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public boolean isAllDay() {
        return allDay;
    }

    public void setAllDay(boolean allDay) {
        this.allDay = allDay;
    }
}
