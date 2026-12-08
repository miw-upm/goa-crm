package es.upm.api.functionaltests;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import java.time.Instant;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;

class PhoneCallResourceFT extends CrmResourceTestSupport {
    @Test
    void rejectsMissingOrNullDirectionAndOccurredAt() {
        for (String field : List.of("direction", "occurredAt")) {
            var input = callInput(Map.of("phoneNumber", "611000001", "contactName", "Ana",
                    "reason", "OTHER", "summary", "Consulta"));
            input.remove(field);
            http.post().uri("/phone-calls").headers(h -> h.setBearerAuth("staff"))
                    .contentType(MediaType.APPLICATION_JSON).body(input).exchange().expectStatus().isBadRequest();
            input.put(field, null);
            http.post().uri("/phone-calls").headers(h -> h.setBearerAuth("staff"))
                    .contentType(MediaType.APPLICATION_JSON).body(input).exchange().expectStatus().isBadRequest();
        }
    }

    @Test
    void newContactIsStoredWithEmployeeAndCorrectedTime() {
        Instant beforeSave = Instant.ofEpochMilli(System.currentTimeMillis());
        Call saved = create(Map.of("phoneNumber","611000001","contactName","Nuevo contacto",
                "occurredAt","2026-01-20T12:15:00+01:00","reason","PAID_CONSULTATION","summary","Solicita cita"));
        Call read = reread(saved);
        assertThat(read.endedAt()).isBetween(beforeSave, Instant.now()).isEqualTo(saved.endedAt());
        assertThat(read.durationMinutes()).isEqualTo(java.time.Duration.between(
                Instant.parse("2026-01-20T11:15:00Z"), read.endedAt()).toMinutes());
        assertThat(read.contactName()).isEqualTo("Nuevo contacto");
        assertThat(read.task()).isNull();
        assertThat(read.customer()).isNull();
        assertThat(read.engagement()).isNull();
        assertThat(read.occurredAt()).isEqualTo(Instant.parse("2026-01-20T11:15:00Z"));
        assertThat(read.handledBy().getId()).hasToString(EMPLOYEE);
    }

    @Test
    void existingCustomerIsFoundByFragmentAndLinkedToTheirOpenLetter() {
        http.get().uri("/phone-calls/customers?mobile=23").headers(h -> h.setBearerAuth("staff"))
                .exchange().expectStatus().isOk().expectBody().jsonPath("$[0].id").isEqualTo(CUSTOMER)
                .jsonPath("$[0].city").isEqualTo("Alcalá de Henares");
        http.get().uri("/phone-calls/customers/" + CUSTOMER + "/engagements").headers(h -> h.setBearerAuth("staff"))
                .exchange().expectStatus().isOk().expectBody().jsonPath("$[0].procedureTitles[0]").isEqualTo("Herencia")
                .jsonPath("$[1]").doesNotExist();
        Call read = reread(create(Map.of("phoneNumber","666123666",
                "reason","EXISTING_ENGAGEMENT","summary","Llama por la herencia")));
        assertThat(read.customer().getId()).hasToString(CUSTOMER);
        assertThat(read.engagement().getId()).hasToString(LETTER);
        assertThat(read.engagement().getProcedureTitles()).containsExactly("Herencia");
        var input = Map.of("phoneNumber", "666123666", "engagementId", LETTER,
                "reason", "EXISTING_ENGAGEMENT", "summary", "Seguimiento");
        Call second = create(input);
        Call latest = create(input);
        create(Map.of("phoneNumber", "611000001", "contactName", read.contactName(),
                "reason", "OTHER", "summary", "Otro contacto con el mismo nombre"));
        http.get().uri("/phone-calls/customers/" + CUSTOMER + "/recent-calls").headers(h -> h.setBearerAuth("staff"))
                .exchange().expectStatus().isOk().expectBody(Call[].class).value(calls ->
                        assertThat(calls).extracting(Call::id).containsExactly(latest.id(), second.id()));
    }

    @Test
    void searchesByPartialContactNameAndInclusiveCallDate() {
        Call match = create(Map.of("phoneNumber","611000001","contactName","Ana Prueba CRM",
                "occurredAt","2026-01-20T00:00:00+01:00","reason","OTHER","summary","Consulta"));
        create(Map.of("phoneNumber","611000002","contactName","Ana Prueba CRM",
                "occurredAt","2026-01-19T23:59:00+01:00","reason","OTHER","summary","Consulta"));
        create(Map.of("phoneNumber","611000003","contactName","Otro contacto",
                "occurredAt","2026-01-21T09:00:00+01:00","reason","OTHER","summary","Consulta"));
        http.get().uri("/phone-calls?client=prueba&fromDate=2026-01-20").headers(h -> h.setBearerAuth("staff"))
                .exchange().expectStatus().isOk().expectBody(Call[].class).value(calls ->
                        assertThat(calls).extracting(Call::id).containsExactly(match.id()));
    }

    @Test
    void assignsFollowUpToEmployeeWhenRegisteringCall() {
        for (String mobile : List.of("6", "7")) {
            Map<String, String> followUp = new java.util.HashMap<>(Map.of("task", " Confirmar cita ", "followUpDate", "2027-01-15"));
            if (mobile.equals("7")) {
                followUp.put("assigneeMobile", mobile);
                followUp.put("dueDate", "2027-01-17");
            }
            Call call = reread(create(Map.of("phoneNumber","611000001","contactName","Nuevo","reason","OTHER",
                    "summary","Solicita cita","followUp", followUp)));
            assertThat(call.task().type()).isEqualTo("Llamada telefónica");
            assertThat(call.task().createdAt()).isEqualTo(call.endedAt());
            assertThat(call.task().followUp().task()).isEqualTo("Confirmar cita");
            assertThat(call.task().followUp().assignee().getMobile()).isEqualTo(mobile);
            assertThat(call.task().followUp().followUpDate()).hasToString("2027-01-15");
            assertThat(call.task().followUp().dueDate()).isEqualTo(mobile.equals("7") ? java.time.LocalDate.of(2027, 1, 17) : null);
        }
    }

    @Test
    void rejectsIncompleteFollowUpAndCustomerAsAssignee() {
        for (var followUp : List.of(Map.of("task","Confirmar cita"), Map.of("task"," ", "followUpDate","2027-01-15"),
                Map.of("task","Confirmar cita","followUpDate","2027-01-15","dueDate","2027-01-14"),
                Map.of("task","Confirmar cita","assigneeMobile","666123666","followUpDate","2027-01-15"))) {
            http.post().uri("/phone-calls").headers(h -> h.setBearerAuth("staff"))
                    .contentType(MediaType.APPLICATION_JSON).body(callInput(Map.of("phoneNumber","611000001","contactName","Nuevo",
                            "reason","OTHER","summary","Solicita cita","followUp",followUp)))
                    .exchange().expectStatus().isBadRequest();
        }
    }

    @Test
    void rejectsPartialMobileAndUnrelatedLetter() {
        for (var body : List.of(
                Map.of("phoneNumber","23","contactName","Nuevo","reason","OTHER","summary","Consulta"),
                Map.of("phoneNumber","611000001","reason","OTHER","summary","Consulta"),
                Map.of("phoneNumber","611000001","contactName","Nuevo","engagementId",LETTER,"reason","OTHER","summary","Consulta"),
                Map.of("phoneNumber","666123666","engagementId",EMPLOYEE,
                        "reason","OTHER","summary","Consulta"))) {
            http.post().uri("/phone-calls").headers(h -> h.setBearerAuth("staff"))
                    .contentType(MediaType.APPLICATION_JSON).body(callInput(body)).exchange().expectStatus().isBadRequest();
        }
    }
}
