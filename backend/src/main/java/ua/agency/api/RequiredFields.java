package ua.agency.api;

public final class RequiredFields {
    private RequiredFields() {}

    public static String text(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Заповніть поле «" + field + "».");
        }
        return value.trim();
    }
}
