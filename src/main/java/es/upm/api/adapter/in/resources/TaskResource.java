package es.upm.api.adapter.in.resources;

import es.upm.api.domain.model.*;
import es.upm.miw.security.Security;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.util.List;
import java.util.UUID;
import es.upm.api.domain.services.TaskService;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/tasks")
@PreAuthorize(Security.ADMIN_MANAGER_LAWYER_OPERATOR)
@RequiredArgsConstructor
public class TaskResource {
    private final TaskService service;

    @GetMapping
    public List<TaskRow> find(Principal employee, @RequestParam(defaultValue = "PENDING") FollowUpStatus status) {
        return service.find(employee.getName(), status);
    }

    @PutMapping("/{type}/{id}/complete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void complete(@PathVariable TaskRow.Type type, @PathVariable UUID id, Principal employee) {
        service.complete(type, id, employee.getName());
    }
}
