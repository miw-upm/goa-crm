package es.upm.api.domain.ports.out.crm;

import es.upm.api.domain.model.DocumentRequest;
import es.upm.api.domain.model.FollowUpStatus;
import java.util.List;
import java.util.UUID;

public interface DocumentRequestGateway {
    DocumentRequest create(DocumentRequest request);
    DocumentRequest read(UUID id);
    List<DocumentRequest> find(FollowUpStatus status, UUID assigneeId, String client);
    void receive(UUID id, UUID assigneeId);
}
