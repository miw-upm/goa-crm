package es.upm.api.domain.ports.out.crm;

import es.upm.api.domain.model.WorkTask;
import es.upm.api.domain.model.FollowUpStatus;
import java.util.List;
import java.util.UUID;
import es.upm.api.domain.model.external.UserSnapshot;

public interface WorkTaskGateway {
    WorkTask create(WorkTask request);
    WorkTask read(UUID id);
    List<WorkTask> find(FollowUpStatus status, UUID assigneeId, String client);
    void reassign(UUID id, UserSnapshot assignee);
    void complete(UUID id, UUID assigneeId);
}
