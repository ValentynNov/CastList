package ua.agency.models;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ua.agency.api.CreatedRecord;

@RestController
@RequestMapping("/api/records/models")
public class ModelProfileController {
    private final ModelProfileRepository repository;

    public ModelProfileController(ModelProfileRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<ModelProfile> list() {
        return repository.findAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreatedRecord create(@RequestBody ModelProfile value) {
        return new CreatedRecord(repository.insert(value));
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@PathVariable long id, @RequestBody ModelProfile value) {
        if (!repository.update(id, value)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        if (!repository.delete(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }
}
