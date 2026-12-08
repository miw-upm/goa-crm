package es.upm.api.adapter.in.resources;

import es.upm.api.domain.model.*;
import es.upm.miw.security.Security;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.util.List;
import java.util.UUID;
import es.upm.api.domain.model.creation.WorkTaskCreation;
import es.upm.api.domain.services.WorkTaskService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/work-tasks")
@PreAuthorize(Security.ADMIN_MANAGER_LAWYER_OPERATOR)
@RequiredArgsConstructor
public class WorkTaskResource {
    private final WorkTaskService service;

    @PostMapping
    public WorkTask create(@Valid @RequestBody WorkTaskCreation input, Principal employee) {
        return service.create(input, employee.getName());
    }

    @GetMapping
    public List<WorkTaskEntry> find(@RequestParam(defaultValue = "PENDING") FollowUpStatus status,
                                      @RequestParam(required = false) String client) {
        return service.find(status, client);
    }

    @GetMapping("/{id}")
    public WorkTask read(@PathVariable UUID id) {
        return service.read(id);
    }
}
