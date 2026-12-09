package es.upm.api.domain.services;

import es.upm.api.domain.model.PhoneCall;
import es.upm.api.domain.model.creation.PhoneCallCreation;
import es.upm.api.domain.model.criteria.PhoneCallFindCriteria;
import es.upm.api.domain.model.external.EngagementSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;
import es.upm.api.domain.ports.out.crm.PhoneCallGateway;
import es.upm.api.domain.ports.out.engagement.EngagementFinder;
import es.upm.api.domain.ports.out.user.UserFinder;
import es.upm.miw.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PhoneCallService {
    private final TaskFactory taskFactory;
    private final PhoneCallGateway calls;
    private final UserFinder users;
    private final CrmReferences references;
    private final EngagementFinder engagements;

    public List<UserSnapshot> customers(String fragment) {
        if (!fragment.matches("\\+?\\d{2,15}")) {
            throw new BadRequestException("Introduzca al menos dos cifras del móvil.");
        }
        return users.findCustomers(fragment);
    }

    public List<EngagementSnapshot> openEngagements(UUID customerId) {
        return engagements.findOpen(users.readCustomer(customerId));
    }

    public PhoneCall create(PhoneCallCreation input, String employeeMobile) {
        if (input.task() != null) {
            input.task().validateDates();
        }
        Instant registeredAt = Instant.ofEpochMilli(System.currentTimeMillis());
        Instant endedAt = input.endedAt() == null ? registeredAt : input.endedAt();
        if (endedAt.isBefore(input.occurredAt()) || endedAt.isAfter(registeredAt)) {
            throw new BadRequestException("El fin de la llamada debe estar entre el inicio y el momento actual.");
        }
        UserSnapshot customer = users.customerByMobile(input.phoneNumber()).orElse(null);
        if (customer == null && (!StringUtils.hasText(input.contactName()) || input.engagementId() != null)) {
            throw new BadRequestException("Un contacto nuevo requiere nombre y no tiene hoja de encargo.");
        }
        EngagementSnapshot engagement = customer == null ? null : selectEngagement(engagements.findOpen(customer), input.engagementId());
        var employee = users.readEmployee(employeeMobile);
        PhoneCall call = PhoneCall.builder()
                .id(UUID.randomUUID()).phoneNumber(input.phoneNumber())
                .occurredAt(input.occurredAt()).endedAt(endedAt).direction(input.direction())
                .reason(input.reason()).summary(input.summary().trim()).outcome(input.outcome())
                .contactName(customer == null ? input.contactName().trim() : customer.fullName())
                .handledBy(employee).customer(customer).engagement(engagement)
                .build();
        if (input.task() != null) {
            call.setTask(taskFactory.create(input.task(), "Llamada telefónica", employee, registeredAt, customer, engagement));
        }
        return calls.create(call);
    }

    private EngagementSnapshot selectEngagement(List<EngagementSnapshot> open, UUID selectedId) {
        if (selectedId == null && open.size() > 1) {
            throw new BadRequestException("Seleccione una hoja de encargo.");
        }
        if (selectedId == null) {
            return open.isEmpty() ? null : open.getFirst();
        }
        return open.stream().filter(letter -> selectedId.equals(letter.getId())).findFirst()
                .orElseThrow(() -> new BadRequestException("La hoja ya no está disponible para este cliente."));
    }

    public List<PhoneCall> recentForCustomer(UUID customerId) {
        return references.resolveCalls(calls.recentForCustomer(customerId));
    }

    public PhoneCall read(UUID id) {
        return references.resolve(calls.read(id));
    }

    public List<PhoneCall> findRecent(PhoneCallFindCriteria criteria) {
        var ids = StringUtils.hasText(criteria.client()) ? users.findIds(criteria.client().trim()) : null;
        return references.resolveCalls(calls.findRecent(criteria, ids));
    }
}
