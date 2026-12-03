package ua.agency.clients;

import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ClientRepository {
    private final JdbcClient db;

    public ClientRepository(JdbcClient db) {
        this.db = db;
    }

    public List<Client> findAll() {
        return db.sql("SELECT id, name, contact FROM clients ORDER BY id")
                .query((row, index) -> new Client(
                        row.getLong("id"),
                        row.getString("name"),
                        row.getString("contact")))
                .list();
    }

    public long insert(Client value) {
        return db.sql("""
                INSERT INTO clients (name, contact)
                VALUES (?, ?)
                RETURNING id
                """)
                .params(value.name(), value.contact())
                .query(Long.class)
                .single();
    }

    public boolean update(long id, Client value) {
        return db.sql("""
                UPDATE clients
                SET name = ?, contact = ?
                WHERE id = ?
                """)
                .params(value.name(), value.contact(), id)
                .update() == 1;
    }

    public boolean delete(long id) {
        return db.sql("DELETE FROM clients WHERE id = ?").param(id).update() == 1;
    }
}
