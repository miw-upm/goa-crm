package es.upm.api.adapter.in.resources;

import es.upm.api.domain.model.Task;
import es.upm.api.domain.model.creation.TaskCreation;
import es.upm.api.domain.services.TaskService;
import es.upm.miw.security.Security;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PostAuthorize;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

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

    @GetMapping("/types")
    public List<String> findTaskTypes() {
        return service.findTaskTypes();
    }

    @GetMapping("/{id}")
    @PostAuthorize(Security.ADMIN_MANAGER + Security.OR + "returnObject.assignee().getMobile() == authentication.name")
    public Task read(@PathVariable UUID id) {
        return service.read(id);
    }
}
