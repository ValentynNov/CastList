package ua.agency.castings;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ua.agency.api.CreatedRecord;

@RestController
@RequestMapping("/api/records/castings")
public class CastingController {
    private final CastingRepository repository;

    private final CastingScheduleService schedule;

    public CastingController(CastingRepository repository, CastingScheduleService schedule) {
        this.repository = repository;
        this.schedule = schedule;
    }

    @GetMapping
    public List<Casting> list() {
        return repository.findAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreatedRecord create(@RequestBody Casting value) {
        return new CreatedRecord(repository.insert(value));
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@PathVariable long id, @RequestBody Casting value) {
        schedule.reschedule(id, value);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        if (!repository.delete(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }
}
