package ua.agency.models;

import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ModelProfileRepository {
    private final JdbcClient db;

    public ModelProfileRepository(JdbcClient db) {
        this.db = db;
    }

    public List<ModelProfile> findAll() {
        return db.sql("SELECT id, name, specialty, contact FROM models ORDER BY id")
                .query((row, index) -> new ModelProfile(
                        row.getLong("id"),
                        row.getString("name"),
                        row.getString("specialty"),
                        row.getString("contact")))
                .list();
    }

    public long insert(ModelProfile value) {
        return db.sql("""
                INSERT INTO models (name, specialty, contact)
                VALUES (?, ?, ?)
                RETURNING id
                """)
                .params(value.name(), value.specialty(), value.contact())
                .query(Long.class)
                .single();
    }

    public boolean update(long id, ModelProfile value) {
        return db.sql("""
                UPDATE models
                SET name = ?, specialty = ?, contact = ?
                WHERE id = ?
                """)
                .params(value.name(), value.specialty(), value.contact(), id)
                .update() == 1;
    }

    public boolean delete(long id) {
        return db.sql("DELETE FROM models WHERE id = ?").param(id).update() == 1;
    }
}
