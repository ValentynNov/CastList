package ua.agency.api;

import java.util.Map;
import java.util.Objects;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice
public class ApiErrorHandler {
    @ExceptionHandler(ua.agency.castings.CastingScheduleService.ScheduleConflict.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    Map<String,String> scheduleConflict(RuntimeException error) {
        return Map.of("message", error.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    Map<String, String> conflict(DataIntegrityViolationException ex) {
        Throwable cause = ex.getMostSpecificCause();
        String state = cause instanceof java.sql.SQLException sql ? sql.getSQLState() : "";
        String message = switch (Objects.toString(state, "")) {
            case "23505" -> "Модель уже має заявку на цей кастинг.";
            case "23503" -> "Перевірте пов’язані записи. Щоб видалити батьківський запис, спочатку вилучіть залежні.";
            default -> "Значення виходить за межі обмежень таблиці.";
        };
        return Map.of("message", message);
    }

    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String, String> invalidBody(org.springframework.http.converter.HttpMessageNotReadableException error) {
        Throwable cause = error.getMostSpecificCause();
        String message = cause instanceof IllegalArgumentException && cause.getMessage() != null
                ? cause.getMessage() : "Перевірте формат дати, числових ключів та статус заявки.";
        return Map.of("message", message);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String, String> invalid(IllegalArgumentException error) {
        return Map.of("message", error.getMessage());
    }
}
