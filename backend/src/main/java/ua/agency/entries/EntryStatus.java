package ua.agency.entries;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum EntryStatus {
    SUBMITTED("Подано"),
    APPROVED("Затверджено"),
    RESERVE("Резерв"),
    DECLINED("Відхилено");

    private final String label;

    EntryStatus(String label) {
        this.label = label;
    }

    @JsonValue
    public String label() {
        return label;
    }

    @JsonCreator
    public static EntryStatus fromLabel(String value) {
        for (EntryStatus status : values()) {
            if (status.label.equals(value.trim())) {
                return status;
            }
        }
        throw new IllegalArgumentException("Невідомий статус заявки.");
    }
}
