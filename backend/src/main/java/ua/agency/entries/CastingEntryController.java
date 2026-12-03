package ua.agency.entries;

import java.util.List;
import java.security.Principal;
import ua.agency.castings.CastingScheduleService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ua.agency.api.CreatedRecord;

@RestController
@RequestMapping("/api/records/entries")
public class CastingEntryController {
    private final CastingEntryRepository repository;

    private final CastingScheduleService schedule;

    public CastingEntryController(CastingEntryRepository repository, CastingScheduleService schedule) {
        this.repository = repository;
        this.schedule = schedule;
    }

    @GetMapping
    public List<CastingEntry> list() {
        return repository.findAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreatedRecord create(@RequestBody CastingEntry value, Principal manager) {
        return new CreatedRecord(schedule.register(value, manager.getName()));
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@PathVariable long id, @RequestBody CastingEntry value, Principal manager) {
        schedule.decide(id, value, manager.getName());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id, Principal manager) {
        schedule.withdraw(id, manager.getName());
    }
}
