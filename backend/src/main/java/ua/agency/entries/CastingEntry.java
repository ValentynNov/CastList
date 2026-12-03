package ua.agency.entries;

import com.fasterxml.jackson.annotation.JsonProperty;


public record CastingEntry(
        @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long id,
        @JsonProperty("casting_id") Long castingId,
        @JsonProperty("model_id") Long modelId,
        EntryStatus status
) {
    public CastingEntry {
        if (castingId == null) {
            throw new IllegalArgumentException("Заповніть поле «Кастинг».");
        }
        if (modelId == null) {
            throw new IllegalArgumentException("Заповніть поле «Модель».");
        }
        if (status == null) {
            throw new IllegalArgumentException("Заповніть поле «Статус».");
        }
    }
}
