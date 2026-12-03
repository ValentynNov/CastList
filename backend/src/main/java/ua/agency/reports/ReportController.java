package ua.agency.reports;

import java.time.LocalDate;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
    private final CastingReports reports;

    public ReportController(CastingReports reports) {
        this.reports = reports;
    }

    @GetMapping("/candidates")
    public List<CastingReports.Candidate> candidates(@RequestParam long casting) {
        return reports.candidates(casting);
    }

    @GetMapping("/calendar")
    public List<CastingReports.CalendarEvent> calendar(@RequestParam LocalDate start, @RequestParam LocalDate finish) {
        if (start.isAfter(finish)) {
            throw new IllegalArgumentException("Кінець періоду передує початку.");
        }
        return reports.calendar(start, finish);
    }

    @GetMapping("/approved")
    public List<CastingReports.ApprovedModel> approved(@RequestParam long project) {
        return reports.approved(project);
    }
}
