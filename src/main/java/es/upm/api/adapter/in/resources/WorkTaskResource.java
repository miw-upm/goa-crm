package es.upm.api.adapter.in.resources;

import es.upm.api.domain.model.*;
import es.upm.miw.security.Security;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.util.List;
import java.util.UUID;
import es.upm.api.domain.model.creation.TaskCreation;
import es.upm.api.domain.services.TaskService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/work-tasks")
@PreAuthorize(Security.ADMIN_MANAGER_LAWYER_OPERATOR)
@RequiredArgsConstructor
public class WorkTaskResource {
    private final TaskService service;

    @PostMapping
    public Task create(@Valid @RequestBody TaskCreation input, Principal employee) {
        return service.create(input, employee.getName());
    }

    @GetMapping
    public List<TaskRow> find(@RequestParam(defaultValue = "PENDING") TaskStatus status,
                                      @RequestParam(required = false) String client) {
        return service.list(null, status, client);
    }

    @GetMapping("/types")
    public List<String> findTaskTypes() {
        return service.findTaskTypes();
    }

    @GetMapping("/{id}")
    public Task read(@PathVariable UUID id) {
        return service.read(id);
    }
}
