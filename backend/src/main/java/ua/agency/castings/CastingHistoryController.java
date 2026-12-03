package ua.agency.castings;

import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/castings")
public class CastingHistoryController {
    public record Decision(String modelName, String previousStatus, String newStatus, String manager, OffsetDateTime changedAt) {}
    private final JdbcClient db;

    public CastingHistoryController(JdbcClient db) { this.db = db; }

    @GetMapping("/{id}/history")
    public List<Decision> history(@PathVariable long id) {
        return db.sql("""
                SELECT model_name, previous_status, new_status, manager, changed_at
                FROM entry_history WHERE casting_id = ? ORDER BY id DESC
                """).param(id).query(Decision.class).list();
    }
}
