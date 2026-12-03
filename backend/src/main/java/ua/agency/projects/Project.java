package ua.agency.projects;

import com.fasterxml.jackson.annotation.JsonProperty;
import static ua.agency.api.RequiredFields.text;

public record Project(
        @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long id,
        @JsonProperty("client_id") Long clientId,
        String title,
        String brief
) {
    public Project {
        if (clientId == null) {
            throw new IllegalArgumentException("Заповніть поле «Клієнт».");
        }
        title = text(title, "Назва");
        brief = text(brief, "Завдання");
    }
}
