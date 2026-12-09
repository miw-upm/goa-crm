package es.upm.api.adapter.in.resources;

import es.upm.api.domain.model.Task;
import es.upm.api.domain.model.TaskStatus;
import es.upm.api.domain.model.creation.TaskUpdate;
import es.upm.api.domain.services.TaskService;
import es.upm.miw.security.Security;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/tasks")
@PreAuthorize(Security.ADMIN_MANAGER_LAWYER_OPERATOR)
@RequiredArgsConstructor
public class TaskResource {
    private final TaskService service;

    @GetMapping
    public List<Task> find(Principal employee, @RequestParam(defaultValue = "PENDING") TaskStatus status) {
        return service.find(employee.getName(), status);
    }

    @GetMapping("/team")
    @PreAuthorize(Security.ADMIN_MANAGER)
    public List<Task> team(@RequestParam(defaultValue = "PENDING") TaskStatus status,
                           @RequestParam(required = false) UUID employeeId,
                           @RequestParam(required = false) String client) {
        return service.list(employeeId, status, client);
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateOwn(@PathVariable UUID id,
                          @jakarta.validation.Valid @RequestBody TaskUpdate input, Principal employee) {
        service.update(id, input, employee.getName(), true);
    }

    @PutMapping("/team/{id}")
    @PreAuthorize(Security.ADMIN_MANAGER)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@PathVariable UUID id,
                       @jakarta.validation.Valid @RequestBody TaskUpdate input, Principal employee) {
        service.update(id, input, employee.getName(), false);
    }

    @PutMapping("/team/{id}/assignee")
    @PreAuthorize(Security.ADMIN_MANAGER)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reassign(@PathVariable UUID id,
                         @RequestParam @jakarta.validation.constraints.NotBlank String assigneeMobile, Principal employee) {
        service.reassign(id, assigneeMobile, employee.getName());
    }

    @PutMapping("/{id}/complete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void complete(@PathVariable UUID id, Principal employee) {
        service.complete(id, employee.getName());
    }
}
