package es.upm.api.domain.services;

import es.upm.api.domain.model.*;
import es.upm.api.domain.model.creation.WorkTaskCreation;
import es.upm.api.domain.ports.out.crm.WorkTaskGateway;
import es.upm.api.domain.ports.out.engagement.EngagementFinder;
import es.upm.api.domain.ports.out.user.UserFinder;
import es.upm.miw.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import es.upm.api.domain.ports.out.crm.PhoneCallGateway;

@Service
@RequiredArgsConstructor
public class WorkTaskService {
    private final WorkTaskGateway requests;
    private final PhoneCallGateway calls;
    private final UserFinder users;
    private final EngagementFinder engagements;
    private final FollowUpFactory followUps;

    public WorkTask create(WorkTaskCreation input, String employeeMobile) {
        input.followUp().validateDates();
        if ((input.customerId() == null) != (input.engagementId() == null)) {
            throw new BadRequestException("Indique el cliente y su hoja de encargo.");
        }
        var customer = input.customerId() == null ? null : users.readCustomer(input.customerId());
        var engagement = customer == null ? null : engagements.findOpen(customer).stream().filter(letter -> letter.getId().equals(input.engagementId()))
                .findFirst().orElseThrow(() -> new BadRequestException("Seleccione una hoja de encargo abierta del cliente."));
        var followUp = followUps.create(input.followUp(), users.readEmployee(employeeMobile));
        return requests.create(new WorkTask(UUID.randomUUID(), input.type().trim(), null, null,
                Instant.now(), customer, engagement, followUp));
    }

    public WorkTask read(UUID id) {
        return requests.read(id);
    }

    public List<WorkTaskEntry> find(FollowUpStatus status, String client) {
        var standalone = requests.find(status, null, client).stream()
                .map(task -> new WorkTaskEntry(task, TaskRow.Type.WORK_TASK));
        var telephone = calls.findFollowUps(null, status, client).stream()
                .map(call -> new WorkTaskEntry(call.getTask(), TaskRow.Type.PHONE_CALL));
        return Stream.concat(standalone, telephone)
                .sorted(Comparator.comparing((WorkTaskEntry entry) -> entry.task().followUp(), FollowUp.ORDER)
                        .thenComparing(entry -> entry.task().id())).toList();
    }
}
