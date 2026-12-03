package ua.agency.castings;

import java.time.LocalTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ua.agency.entries.CastingEntry;
import ua.agency.entries.CastingEntryRepository;
import ua.agency.entries.EntryStatus;

@Service
public class CastingScheduleService {
    private final JdbcClient db;
    private final CastingRepository castings;
    private final CastingEntryRepository entries;

    public CastingScheduleService(JdbcClient db, CastingRepository castings, CastingEntryRepository entries) {
        this.db = db;
        this.castings = castings;
        this.entries = entries;
    }

    // The same transaction lock covers approvals and event rescheduling. After waiting,
    // READ COMMITTED reads the preceding manager's decision before checking availability.
    public void lockSchedule() {
        db.sql("SELECT pg_advisory_xact_lock(2718701)").query((r, i) -> true).single();
    }

    @Transactional
    public long register(CastingEntry entry, String manager) {
        lockSchedule();
        long id = entries.insert(entry);
        if (entry.status() == EntryStatus.APPROVED) checkAvailability(entry.castingId(), entry.modelId());
        recordDecision(id, entry, null, entry.status(), manager);
        return id;
    }

    @Transactional
    public void decide(long id, CastingEntry entry, String manager) {
        lockSchedule();
        CastingEntry before = entries.find(id).orElseThrow(CastingScheduleService::missing);
        boolean reassigned = !before.modelId().equals(entry.modelId()) || !before.castingId().equals(entry.castingId());
        if (!entries.update(id, entry)) throw missing();
        if (entry.status() == EntryStatus.APPROVED && (reassigned || before.status() != entry.status())) {
            checkAvailability(entry.castingId(), entry.modelId());
        }
        if (reassigned) {
            recordDecision(id, before, before.status(), null, manager);
            recordDecision(id, entry, null, entry.status(), manager);
        } else if (before.status() != entry.status()) {
            recordDecision(id, entry, before.status(), entry.status(), manager);
        }
    }

    @Transactional
    public void withdraw(long id, String manager) {
        lockSchedule();
        CastingEntry before = entries.find(id).orElseThrow(CastingScheduleService::missing);
        recordDecision(id, before, before.status(), null, manager);
        if (!entries.delete(id)) throw missing();
    }

    @Transactional
    public void reschedule(long id, Casting casting) {
        lockSchedule();
        if (!castings.update(id, casting)) throw missing();
        List<Long> approved = db.sql("SELECT model_id FROM entries WHERE casting_id = ? AND status = ?")
                .params(id, EntryStatus.APPROVED.label()).query(Long.class).list();
        for (long modelId : approved) checkAvailability(id, modelId);
    }

    private void checkAvailability(long castingId, long modelId) {
        if (db.sql("SELECT capacity IS NOT NULL AND approved > capacity FROM casting_slots WHERE id=?")
                .param(castingId).query(Boolean.class).single()) throw new ScheduleConflict("Усі місця вже зайняті.");
        if (db.sql("SELECT availability FROM casting_fit WHERE casting_id=? AND model_id=?")
                .params(castingId, modelId).query(String.class).single().equals("Модель недоступна")) {
            throw new ScheduleConflict("Модель позначила цей час як недоступний.");
        }
        boolean scheduled = db.sql("SELECT start_time IS NOT NULL FROM castings WHERE id = ?")
                .param(castingId).query(Boolean.class).single();
        if (!scheduled) throw new ScheduleConflict("Спочатку задайте час початку й завершення кастингу.");
        db.sql("""
                SELECT other.title, other.start_time, other.end_time, m.name
                FROM castings target
                JOIN castings other ON other.event_date = target.event_date AND other.id <> target.id
                JOIN entries e ON e.casting_id = other.id
                JOIN models m ON m.id = e.model_id
                WHERE target.id = ? AND e.model_id = ? AND e.status = ?
                  AND (other.start_time IS NULL OR
                       (other.start_time < target.end_time AND target.start_time < other.end_time))
                ORDER BY other.start_time NULLS LAST, other.id LIMIT 1
                """).params(castingId, modelId, EntryStatus.APPROVED.label())
                .query((row, i) -> {
                    LocalTime start = row.getObject("start_time", LocalTime.class);
                    String period = start == null ? "час не задано" : start + "–" + row.getObject("end_time", LocalTime.class);
                    return row.getString("name") + " вже бере участь у кастингу «" + row.getString("title")
                            + "» (" + period + "). Перевірте розклад.";
                }).optional().ifPresent(reason -> { throw new ScheduleConflict(reason); });
    }

    private void recordDecision(long id, CastingEntry entry, EntryStatus before, EntryStatus after, String manager) {
        db.sql("""
                INSERT INTO entry_history(entry_id, casting_id, model_name, previous_status, new_status, manager)
                SELECT ?, ?, name, ?, ?, ? FROM models WHERE id = ?
                """).params(id, entry.castingId(), before == null ? null : before.label(),
                        after == null ? null : after.label(), manager, entry.modelId()).update();
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    public static class ScheduleConflict extends RuntimeException {
        public ScheduleConflict(String message) { super(message); }
    }
}
