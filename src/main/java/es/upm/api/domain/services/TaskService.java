package es.upm.api.domain.services;

import es.upm.api.domain.model.*;
import es.upm.api.domain.ports.out.crm.WorkTaskGateway;
import es.upm.api.domain.ports.out.crm.PhoneCallGateway;
import es.upm.api.domain.ports.out.user.UserFinder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class TaskService {
    private final PhoneCallGateway calls;
    private final WorkTaskGateway workTasks;
    private final UserFinder users;
    private final FollowUpFactory followUps;

    public List<TaskRow> find(String mobile, FollowUpStatus status) {
        return findByAssignee(users.readEmployee(mobile).getId(), status);
    }

    public List<TaskRow> findByAssignee(UUID employeeId, FollowUpStatus status) {
        return Stream.concat(calls.findFollowUps(employeeId, status, null).stream().map(TaskRow::from),
                        workTasks.find(status, employeeId, null).stream().map(TaskRow::from))
                .sorted(Comparator.comparing(TaskRow::followUp, FollowUp.ORDER)
                        .thenComparing(row -> row.origin().id())).toList();
    }

    public void reassign(TaskRow.Type type, UUID id, String assigneeMobile, String employeeMobile) {
        var assignee = followUps.resolveAssignee(assigneeMobile, users.readEmployee(employeeMobile));
        switch (type) {
            case PHONE_CALL -> calls.reassign(id, assignee);
            case WORK_TASK -> workTasks.reassign(id, assignee);
        }
    }

    public void complete(TaskRow.Type type, UUID id, String mobile) {
        UUID employeeId = users.readEmployee(mobile).getId();
        switch (type) {
            case PHONE_CALL -> calls.resolve(id, employeeId);
            case WORK_TASK -> workTasks.complete(id, employeeId);
        }
    }
}
