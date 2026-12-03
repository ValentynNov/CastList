package ua.agency.models;

import com.fasterxml.jackson.annotation.JsonProperty;
import static ua.agency.api.RequiredFields.text;

public record ModelProfile(
        @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long id,
        String name,
        String specialty,
        String contact
) {
    public ModelProfile {
        name = text(name, "Назва / ім’я");
        specialty = text(specialty, "Спеціалізація");
        contact = text(contact, "Контакт");
    }
}
