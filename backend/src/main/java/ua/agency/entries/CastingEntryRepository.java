package ua.agency.entries;

import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class CastingEntryRepository {
    private static final RowMapper<CastingEntry> ENTRY = (row, index) -> new CastingEntry(
                        row.getLong("id"),
                        row.getLong("casting_id"),
                        row.getLong("model_id"),
                        EntryStatus.fromLabel(row.getString("status")));

    public Optional<CastingEntry> find(long id) {
        return db.sql("SELECT id, casting_id, model_id, status FROM entries WHERE id = ?").param(id).query(ENTRY).optional();
    }

    private final JdbcClient db;

    public CastingEntryRepository(JdbcClient db) {
        this.db = db;
    }

    public List<CastingEntry> findAll() {
        return db.sql("SELECT id, casting_id, model_id, status FROM entries ORDER BY id")
                .query(ENTRY)
                .list();
    }

    public long insert(CastingEntry value) {
        return db.sql("""
                INSERT INTO entries (casting_id, model_id, status)
                VALUES (?, ?, ?)
                RETURNING id
                """)
                .params(value.castingId(), value.modelId(), value.status().label())
                .query(Long.class)
                .single();
    }

    public boolean update(long id, CastingEntry value) {
        return db.sql("""
                UPDATE entries
                SET casting_id = ?, model_id = ?, status = ?
                WHERE id = ?
                """)
                .params(value.castingId(), value.modelId(), value.status().label(), id)
                .update() == 1;
    }

    public boolean delete(long id) {
        return db.sql("DELETE FROM entries WHERE id = ?").param(id).update() == 1;
    }
}
