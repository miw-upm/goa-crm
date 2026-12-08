package es.upm.api.domain.services;

import es.upm.api.domain.model.CallDirection;
import es.upm.api.domain.model.PhoneCall;
import es.upm.api.domain.model.FollowUpStatus;
import es.upm.api.domain.model.criteria.PhoneCallFindCriteria;
import es.upm.api.domain.model.creation.PhoneCallCreation;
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
    private final FollowUpFactory followUps;
    private final PhoneCallGateway calls;
    private final UserFinder users;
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
        Instant endedAt = Instant.ofEpochMilli(System.currentTimeMillis());
        PhoneCall call = PhoneCall.builder().id(UUID.randomUUID()).phoneNumber(input.phoneNumber()).endedAt(endedAt)
                .occurredAt(input.occurredAt() == null ? endedAt : input.occurredAt())
                .direction(input.direction() == null ? CallDirection.INCOMING : input.direction())
                .reason(input.reason()).summary(input.summary().trim()).outcome(input.outcome())
                .handledBy(users.readEmployee(employeeMobile)).build();
        if (input.customerId() == null) {
            if (!StringUtils.hasText(input.contactName()) || input.engagementId() != null) {
                throw new BadRequestException("Un contacto nuevo requiere nombre y no tiene hoja de encargo.");
            }
            if (users.customerByMobile(input.phoneNumber()).isPresent()) {
                throw new BadRequestException("El móvil pertenece a un cliente. Selecciónelo en el buscador.");
            }
            call.setContactName(input.contactName().trim());
        } else {
            UserSnapshot customer = users.readCustomer(input.customerId());
            if (!input.phoneNumber().equals(customer.getMobile())) {
                throw new BadRequestException("El móvil no coincide con el cliente seleccionado.");
            }
            call.setCustomer(customer);
            call.setContactName(customer.fullName());
            List<EngagementSnapshot> open = engagements.findOpen(customer);
            if (input.engagementId() != null) {
                call.setEngagement(open.stream().filter(letter -> input.engagementId().equals(letter.getId()))
                        .findFirst().orElseThrow(() -> new BadRequestException("La hoja ya no está disponible para este cliente.")));
            } else if (open.size() == 1) {
                call.setEngagement(open.getFirst());
            } else if (!open.isEmpty()) {
                throw new BadRequestException("Seleccione una hoja de encargo.");
            }
        }
        if (input.followUp() != null) {
            call.setFollowUp(followUps.create(input.followUp(), call.getHandledBy()));
        }
        return calls.create(call);
    }

    public List<PhoneCall> findFollowUps(String employeeMobile, FollowUpStatus status) {
        return calls.findFollowUps(users.readEmployee(employeeMobile).getId(), status);
    }

    public void resolve(UUID callId, String employeeMobile) {
        calls.resolve(callId, users.readEmployee(employeeMobile).getId());
    }

    public List<PhoneCall> recentForCustomer(UUID customerId) {
        return calls.recentForCustomer(customerId);
    }

    public PhoneCall read(UUID id) {
        return calls.read(id);
    }

    public List<PhoneCall> findRecent(PhoneCallFindCriteria criteria) {
        return calls.findRecent(criteria);
    }
}
