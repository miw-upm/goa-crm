package es.upm.api.adapter.in.resources;

import es.upm.api.domain.model.PhoneCall;
import es.upm.api.domain.model.criteria.PhoneCallFindCriteria;
import es.upm.api.domain.model.creation.PhoneCallCreation;
import es.upm.api.domain.model.external.EngagementSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;
import es.upm.api.domain.services.PhoneCallService;
import es.upm.miw.security.Security;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping(PhoneCallResource.PHONE_CALLS)
@PreAuthorize(Security.ADMIN_MANAGER_LAWYER_OPERATOR)
@RequiredArgsConstructor
public class PhoneCallResource {
    public static final String PHONE_CALLS = "/phone-calls";
    private final PhoneCallService service;
    private final HttpServletRequest request;

    private PhoneCall visibleCall(PhoneCall call) {
        if (call.getTask() != null && !request.isUserInRole("admin") && !request.isUserInRole("manager")
                && !request.getUserPrincipal().getName().equals(call.getTask().assignee().getMobile())) {
            call.setTask(null);
        }
        return call;
    }

    @PostMapping
    public PhoneCall create(@Valid @RequestBody PhoneCallCreation input, Principal employee) {
        return service.create(input, employee.getName());
    }

    @GetMapping
    public List<PhoneCall> findRecent(PhoneCallFindCriteria criteria) {
        return service.findRecent(criteria).stream().map(this::visibleCall)
                .filter(call -> criteria.taskId() == null || call.getTask() != null).toList();
    }

    @GetMapping("/{id}")
    public PhoneCall read(@PathVariable UUID id) {
        return visibleCall(service.read(id));
    }

    @GetMapping("/customers")
    public List<UserSnapshot> customers(@RequestParam String mobile) {
        return service.customers(mobile);
    }

    @GetMapping("/customers/{id}/recent-calls")
    public List<PhoneCall> recentForCustomer(@PathVariable UUID id) {
        return service.recentForCustomer(id).stream().map(this::visibleCall).toList();
    }

    @GetMapping("/customers/{id}/engagements")
    public List<EngagementSnapshot> openEngagements(@PathVariable UUID id) {
        return service.openEngagements(id);
    }
}
