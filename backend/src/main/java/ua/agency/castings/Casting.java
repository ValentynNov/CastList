package ua.agency.castings;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import java.time.LocalTime;
import static ua.agency.api.RequiredFields.text;

public record Casting(
        @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long id,
        @JsonProperty("project_id") Long projectId,
        String title,
        @JsonProperty("event_date") LocalDate eventDate,
        @JsonProperty("start_time") LocalTime startTime,
        @JsonProperty("end_time") LocalTime endTime,
        String location
) {
    public Casting {
        if (projectId == null) {
            throw new IllegalArgumentException("Заповніть поле «Замовлення».");
        }
        title = text(title, "Назва");
        if (eventDate == null) {
            throw new IllegalArgumentException("Заповніть поле «Дата кастингу».");
        }
        if ((startTime == null) != (endTime == null) || (startTime != null && !startTime.isBefore(endTime))) {
            throw new IllegalArgumentException("Час завершення має бути пізніше початку того самого дня.");
        }
        location = text(location, "Місце");
    }
}
