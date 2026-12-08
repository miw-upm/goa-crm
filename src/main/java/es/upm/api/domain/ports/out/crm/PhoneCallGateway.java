package es.upm.api.domain.ports.out.crm;

import es.upm.api.domain.model.PhoneCall;
import es.upm.api.domain.model.Task;
import es.upm.api.domain.model.TaskStatus;
import es.upm.api.domain.model.criteria.PhoneCallFindCriteria;
import java.util.List;
import java.util.UUID;
import es.upm.api.domain.model.external.UserSnapshot;

public interface PhoneCallGateway {
    List<String> findTaskTypes();
    List<PhoneCall> findTasks(UUID employeeId, TaskStatus status, String client, List<UUID> customerIds);
    void updateTask(UUID id, Task task);
    void reassign(UUID id, UserSnapshot assignee);
    void resolve(UUID callId, UUID employeeId);
    List<PhoneCall> recentForCustomer(UUID customerId);
    PhoneCall read(UUID id);
    PhoneCall create(PhoneCall call);
    List<PhoneCall> findRecent(PhoneCallFindCriteria criteria, List<UUID> customerIds);
}
