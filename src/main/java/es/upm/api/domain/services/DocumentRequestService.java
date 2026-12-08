package es.upm.api.domain.services;

import es.upm.api.domain.model.*;
import es.upm.api.domain.model.creation.DocumentRequestCreation;
import es.upm.api.domain.ports.out.crm.DocumentRequestGateway;
import es.upm.api.domain.ports.out.engagement.EngagementFinder;
import es.upm.api.domain.ports.out.user.UserFinder;
import es.upm.miw.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DocumentRequestService {
    private final DocumentRequestGateway requests;
    private final UserFinder users;
    private final EngagementFinder engagements;
    private final FollowUpFactory followUps;

    public DocumentRequest create(DocumentRequestCreation input, String employeeMobile) {
        input.followUp().validateDates();
        var customer = users.readCustomer(input.customerId());
        var engagement = engagements.findOpen(customer).stream().filter(letter -> letter.getId().equals(input.engagementId()))
                .findFirst().orElseThrow(() -> new BadRequestException("Seleccione una hoja de encargo abierta del cliente."));
        var followUp = followUps.create(input.followUp(), users.readEmployee(employeeMobile));
        return requests.create(new DocumentRequest(UUID.randomUUID(), input.documentName().trim(), input.requestedFrom().trim(),
                Instant.now(), customer, engagement, followUp));
    }

    public DocumentRequest read(UUID id) {
        return requests.read(id);
    }

    public List<DocumentRequest> find(FollowUpStatus status, String client) {
        return requests.find(status, null, client);
    }
}
