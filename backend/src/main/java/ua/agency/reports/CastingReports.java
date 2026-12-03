package ua.agency.reports;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class CastingReports {
    public record Candidate(String model, String specialty, String status) {}
    public record CalendarEvent(@JsonProperty("event_date") LocalDate eventDate, String casting,
                                String location, String project) {}
    public record ApprovedModel(String model, String casting, @JsonProperty("event_date") LocalDate eventDate,
                                String contact) {}

    private final JdbcClient db;
    private final String candidatesSql;
    private final String calendarSql;
    private final String approvedSql;

    public CastingReports(JdbcClient db) throws IOException {
        this.db = db;
        candidatesSql = readQuery("candidates.sql");
        calendarSql = readQuery("calendar.sql");
        approvedSql = readQuery("approved.sql");
    }

    public List<Candidate> candidates(long castingId) {
        return db.sql(candidatesSql).param("casting", castingId).query(Candidate.class).list();
    }

    public List<CalendarEvent> calendar(LocalDate start, LocalDate finish) {
        return db.sql(calendarSql).param("start", start).param("finish", finish).query(CalendarEvent.class).list();
    }

    public List<ApprovedModel> approved(long projectId) {
        return db.sql(approvedSql).param("project", projectId).query(ApprovedModel.class).list();
    }

    private static String readQuery(String file) throws IOException {
        return new ClassPathResource("queries/" + file).getContentAsString(StandardCharsets.UTF_8);
    }
}
