package ua.agency.projects;

import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ProjectRepository {
    private final JdbcClient db;

    public ProjectRepository(JdbcClient db) {
        this.db = db;
    }

    public List<Project> findAll() {
        return db.sql("SELECT id, client_id, title, brief FROM projects ORDER BY id")
                .query((row, index) -> new Project(
                        row.getLong("id"),
                        row.getLong("client_id"),
                        row.getString("title"),
                        row.getString("brief")))
                .list();
    }

    public long insert(Project value) {
        return db.sql("""
                INSERT INTO projects (client_id, title, brief)
                VALUES (?, ?, ?)
                RETURNING id
                """)
                .params(value.clientId(), value.title(), value.brief())
                .query(Long.class)
                .single();
    }

    public boolean update(long id, Project value) {
        return db.sql("""
                UPDATE projects
                SET client_id = ?, title = ?, brief = ?
                WHERE id = ?
                """)
                .params(value.clientId(), value.title(), value.brief(), id)
                .update() == 1;
    }

    public boolean delete(long id) {
        return db.sql("DELETE FROM projects WHERE id = ?").param(id).update() == 1;
    }
}
