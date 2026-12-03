package ua.agency.auth;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class ModelPortal {
    private final JdbcClient db;
    private final PasswordEncoder encoder;
    private final String managerLogin;

    public ModelPortal(JdbcClient db, PasswordEncoder encoder, @Value("${CASTLIST_MANAGER:manager}") String managerLogin) {
        this.db = db;
        this.encoder = encoder;
        this.managerLogin = managerLogin;
    }

    static long modelId(String login) {
        if (login.matches("model-[1-9][0-9]{0,18}")) {
            try {
                return Long.parseLong(login.substring(6));
            } catch (NumberFormatException ignored) {
                // The identifier exceeds PostgreSQL bigint.
            }
        }
        throw new UsernameNotFoundException("Невідомий обліковий запис.");
    }

    public record Credentials(String password) {}
    public record Assignment(long entryId, boolean cancellable, String casting, String project, LocalDate date, LocalTime startTime,
                             LocalTime endTime, String location, String status) {}

    @PutMapping("/api/models/{id}/access")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void grant(@PathVariable long id, @RequestBody Credentials credentials) {
        if (managerLogin.equals("model-" + id)) throw new IllegalArgumentException("Цей логін належить менеджеру.");
        String password = credentials.password();
        if (password == null || password.isBlank() || password.length() < 10 ||
                password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Пароль має містити від 10 символів і до 72 байтів.");
        }
        if (db.sql("UPDATE models SET password_hash = ? WHERE id = ?")
                .params(encoder.encode(password), id).update() == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    @GetMapping("/api/me/castings")
    public List<Assignment> mine(Principal principal) {
        return db.sql("""
                SELECT e.id AS entry_id, (e.status IN ('Подано','Резерв','Затверджено') AND
                       c.event_date+coalesce(c.start_time,time '00:00')>now() AT TIME ZONE 'Europe/Kyiv') AS cancellable,
                       c.title AS casting, p.title AS project, c.event_date AS date,
                       c.start_time, c.end_time, c.location, e.status
                FROM entries e JOIN castings c ON c.id = e.casting_id
                JOIN projects p ON p.id = c.project_id
                WHERE e.model_id = ?
                ORDER BY c.event_date, c.start_time NULLS LAST, c.id
                """).param(modelId(principal.getName())).query(Assignment.class).list();
    }
}
