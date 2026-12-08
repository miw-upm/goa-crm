package es.upm.api.adapter.in.resources;

import es.upm.api.domain.model.*;
import es.upm.miw.security.Security;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.util.List;
import java.util.UUID;
import es.upm.api.domain.model.creation.DocumentRequestCreation;
import es.upm.api.domain.services.DocumentRequestService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/document-requests")
@PreAuthorize(Security.ADMIN_MANAGER_LAWYER_OPERATOR)
@RequiredArgsConstructor
public class DocumentRequestResource {
    private final DocumentRequestService service;

    @PostMapping
    public DocumentRequest create(@Valid @RequestBody DocumentRequestCreation input, Principal employee) {
        return service.create(input, employee.getName());
    }

    @GetMapping
    public List<DocumentRequest> find(@RequestParam(defaultValue = "PENDING") FollowUpStatus status,
                                      @RequestParam(required = false) String client) {
        return service.find(status, client);
    }

    @GetMapping("/{id}")
    public DocumentRequest read(@PathVariable UUID id) {
        return service.read(id);
    }
}
