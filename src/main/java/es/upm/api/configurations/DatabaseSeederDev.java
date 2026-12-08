package es.upm.api.configurations;

import es.upm.api.adapter.out.crm.mongo.worktask.TaskEntity;
import es.upm.api.adapter.out.crm.mongo.phonecall.PhoneCallEntity;
import es.upm.api.domain.model.CallDirection;
import es.upm.api.domain.model.CallReason;
import es.upm.api.domain.model.Task;
import es.upm.api.domain.model.Priority;
import es.upm.api.domain.model.PhoneCall;
import es.upm.api.domain.model.external.EngagementSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Log4j2
@Service
@Profile({"dev", "test"})
@RequiredArgsConstructor
public class DatabaseSeederDev {
    private final MongoTemplate mongo;

    @PostConstruct
    public void deleteAllAndInitializeAndSeedDataBase() {
        this.mongo.remove(new Query(), PhoneCallEntity.class);
        this.mongo.remove(new Query(), TaskEntity.class);
        this.seedDataBaseJava();
        log.info("Datos de ejemplo del CRM cargados: 2 llamadas y 3 tareas");
    }

    private void seedDataBaseJava() {
        UserSnapshot operator = new UserSnapshot(UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeffff000f"),
                "Operator1", "Sánchez Pérez", "600000112", "Cádiz", "OPERATOR", true);
        UserSnapshot admin6 = new UserSnapshot(UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeffff000c"),
                "Admin6", null, "6", null, "ADMIN", true);
        UserSnapshot customer = new UserSnapshot(UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeffff0004"),
                "cliente4", "Romero Navarro", "600000104", "Sevilla", "CUSTOMER", true);
        EngagementSnapshot engagement = EngagementSnapshot.builder()
                .id(UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeffff0001"))
                .procedureTitles(List.of("División de Herencia", "Herencia notarial")).build();
        Instant now = Instant.now();
        LocalDate today = now.atZone(PhoneCall.OFFICE_ZONE).toLocalDate();
        Instant yesterday = now.minus(1, ChronoUnit.DAYS);

        PhoneCall incoming = PhoneCall.builder()
                .id(UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeffff0000"))
                .direction(CallDirection.INCOMING).occurredAt(now.minus(5, ChronoUnit.MINUTES)).endedAt(now)
                .contactName("Ana Martín").phoneNumber("699000001").handledBy(operator)
                .reason(CallReason.POTENTIAL_ENGAGEMENT).summary("Solicita una primera cita de consulta.")
                .build();
        incoming.setTask(new Task(UUID.randomUUID(), "Llamada telefónica", "Confirmar la cita", Priority.NORMAL,
                admin6, now, today, today.plusDays(2), null, null, null));
        this.mongo.insert(new TaskEntity(incoming.getTask()));
        this.mongo.insert(new PhoneCallEntity(incoming));
        this.mongo.insert(new PhoneCallEntity(PhoneCall.builder()
                .id(UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeffff0001"))
                .direction(CallDirection.INCOMING).occurredAt(yesterday.minus(8, ChronoUnit.MINUTES)).endedAt(yesterday)
                .contactName(customer.fullName()).phoneNumber(customer.getMobile()).handledBy(operator)
                .customer(customer).engagement(engagement).reason(CallReason.EXISTING_ENGAGEMENT)
                .summary("Pregunta por la documentación de la herencia.")
                .outcome("Se le informa del estado de la solicitud.").build()));

        this.mongo.insert(new TaskEntity(new Task(UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeffff0002"),
                "Documento", "Comprobar la recepción de la nota simple", Priority.HIGH, admin6,
                yesterday, today, today.plusDays(5), null, customer, engagement)));
        this.mongo.insert(new TaskEntity(new Task(UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeffff0003"),
                "Documento", "Recoger la copia del testamento", Priority.LOW, operator,
                now.minus(3, ChronoUnit.DAYS), today.minusDays(1), null, yesterday, customer, engagement)));
    }
}
