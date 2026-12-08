package es.upm.api.domain.services;

import es.upm.api.domain.model.*;
import es.upm.api.domain.ports.out.crm.DocumentRequestGateway;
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
    private final DocumentRequestGateway documents;
    private final UserFinder users;

    public List<TaskRow> find(String mobile, FollowUpStatus status) {
        return findByAssignee(users.readEmployee(mobile).getId(), status);
    }

    public List<TaskRow> findByAssignee(UUID employeeId, FollowUpStatus status) {
        return Stream.concat(calls.findFollowUps(employeeId, status).stream().map(TaskRow::from),
                        documents.find(status, employeeId, null).stream().map(TaskRow::from))
                .sorted(Comparator.comparing((TaskRow row) -> row.followUp().followUpDate(), Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(row -> row.origin().id())).toList();
    }

    public void reassign(TaskRow.Type type, UUID id, String assigneeMobile, String employeeMobile) {
        var assignee = assigneeMobile.equals(employeeMobile)
                ? users.readEmployee(employeeMobile) : users.readAssignableEmployee(assigneeMobile);
        switch (type) {
            case PHONE_CALL -> calls.reassign(id, assignee);
            case DOCUMENT_REQUEST -> documents.reassign(id, assignee);
        }
    }

    public void complete(TaskRow.Type type, UUID id, String mobile) {
        UUID employeeId = users.readEmployee(mobile).getId();
        switch (type) {
            case PHONE_CALL -> calls.resolve(id, employeeId);
            case DOCUMENT_REQUEST -> documents.receive(id, employeeId);
        }
    }
}
