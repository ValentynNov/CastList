package ua.agency.castings;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class CastingRepository {
    private final JdbcClient db;

    public CastingRepository(JdbcClient db) {
        this.db = db;
    }

    public List<Casting> findAll() {
        return db.sql("SELECT id, project_id, title, event_date, start_time, end_time, location FROM castings ORDER BY id")
                .query((row, index) -> new Casting(
                        row.getLong("id"),
                        row.getLong("project_id"),
                        row.getString("title"),
                        row.getObject("event_date", LocalDate.class),
                        row.getObject("start_time", LocalTime.class),
                        row.getObject("end_time", LocalTime.class),
                        row.getString("location")))
                .list();
    }

    public long insert(Casting value) {
        return db.sql("""
                INSERT INTO castings (project_id, title, event_date, start_time, end_time, location)
                VALUES (?, ?, ?, ?, ?, ?)
                RETURNING id
                """)
                .params(value.projectId(), value.title(), value.eventDate(), value.startTime(), value.endTime(), value.location())
                .query(Long.class)
                .single();
    }

    public boolean update(long id, Casting value) {
        return db.sql("""
                UPDATE castings
                SET project_id = ?, title = ?, event_date = ?, start_time = ?, end_time = ?, location = ?
                WHERE id = ?
                """)
                .params(value.projectId(), value.title(), value.eventDate(), value.startTime(), value.endTime(), value.location(), id)
                .update() == 1;
    }

    public boolean delete(long id) {
        return db.sql("DELETE FROM castings WHERE id = ?").param(id).update() == 1;
    }
}
