package es.upm.api.domain.services;

import es.upm.api.domain.model.PhoneCall;
import es.upm.api.domain.model.Task;
import es.upm.api.domain.model.external.EngagementSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;
import es.upm.api.domain.ports.out.engagement.EngagementFinder;
import es.upm.api.domain.ports.out.user.UserFinder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import java.util.UUID;

@Component
@RequestScope
@RequiredArgsConstructor
public class CrmReferences {
    private final UserFinder users;
    private final EngagementFinder engagements;
    private final Map<UUID, UserSnapshot> people = new HashMap<>();
    private final Map<UUID, EngagementSnapshot> letters = new HashMap<>();

    public void loadUsers(List<PhoneCall> calls, List<Task> tasks) {
        var participants = calls.stream().flatMap(call -> Stream.of(call.getCustomer(), call.getHandledBy()));
        var taskUsers = Stream.concat(tasks.stream(), calls.stream().map(PhoneCall::getTask))
                .filter(Objects::nonNull).flatMap(task -> Stream.of(task.assignee(), task.customer()));
        var ids = Stream.concat(participants, taskUsers).filter(Objects::nonNull)
                .map(UserSnapshot::getId).filter(id -> !people.containsKey(id)).distinct().toList();
        users.readByIds(ids).forEach(user -> people.put(user.getId(), user));
    }

    public List<PhoneCall> resolveCalls(List<PhoneCall> calls) {
        loadUsers(calls, List.of());
        return calls.stream().map(this::resolve).toList();
    }

    private UserSnapshot user(UserSnapshot reference) {
        return reference == null ? null : people.computeIfAbsent(reference.getId(), users::readById);
    }

    private EngagementSnapshot engagement(EngagementSnapshot reference) {
        return reference == null ? null : letters.computeIfAbsent(reference.getId(), engagements::readById);
    }

    public Task resolve(Task task) {
        if (task == null) return null;
        return new Task(task.id(), task.type(), task.description(), task.priority(), user(task.assignee()),
                task.createdAt(), task.reviewDate(), task.dueDate(), task.resolvedAt(),
                user(task.customer()), engagement(task.engagement()));
    }

    public PhoneCall resolve(PhoneCall call) {
        call.setCustomer(user(call.getCustomer()));
        if (call.getCustomer() != null) call.setContactName(call.getCustomer().fullName());
        call.setHandledBy(user(call.getHandledBy()));
        call.setEngagement(engagement(call.getEngagement()));
        call.setTask(resolve(call.getTask()));
        return call;
    }
}
