package ua.agency.clients;

import com.fasterxml.jackson.annotation.JsonProperty;
import static ua.agency.api.RequiredFields.text;

public record Client(
        @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long id,
        String name,
        String contact
) {
    public Client {
        name = text(name, "Назва / ім’я");
        contact = text(contact, "Контакт");
    }
}
