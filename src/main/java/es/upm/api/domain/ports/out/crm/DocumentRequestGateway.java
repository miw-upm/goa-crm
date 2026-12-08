package es.upm.api.domain.ports.out.crm;

import es.upm.api.domain.model.DocumentRequest;
import es.upm.api.domain.model.FollowUpStatus;
import java.util.List;
import java.util.UUID;
import es.upm.api.domain.model.external.UserSnapshot;

public interface DocumentRequestGateway {
    DocumentRequest create(DocumentRequest request);
    DocumentRequest read(UUID id);
    List<DocumentRequest> find(FollowUpStatus status, UUID assigneeId, String client);
    void reassign(UUID id, UserSnapshot assignee);
    void receive(UUID id, UUID assigneeId);
}
