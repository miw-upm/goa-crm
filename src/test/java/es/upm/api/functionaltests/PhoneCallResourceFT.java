package es.upm.api.functionaltests;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PhoneCallResourceFT extends CrmResourceTestSupport {
    @Test
    void preservesCourtRepresentativeAndLegalAidReasons() {
        for (String reason : List.of("COURT_REPRESENTATIVE", "LEGAL_AID")) {
            Call saved = create(Map.of("phoneNumber", "611000001", "contactName", "Ana",
                    "reason", reason, "summary", "Consulta"));
            assertThat(reread(saved).reason()).isEqualTo(reason);
        }
    }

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
        Call saved = create(Map.of("phoneNumber", "611000001", "contactName", "Nuevo contacto",
                "occurredAt", "2026-01-20T12:15:00+01:00", "reason", "PAID_CONSULTATION", "summary", "Solicita cita"));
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
    void pastCallKeepsBothTimesAndCreatesItsTaskAtRegistration() {
        var beforeSave = Instant.ofEpochMilli(System.currentTimeMillis());
        var saved = create(Map.of("phoneNumber", "611000001", "contactName", "Ana", "reason", "OTHER",
                "summary", "Consulta", "occurredAt", "2025-01-20T23:55:00Z", "endedAt", "2025-01-21T00:05:00Z",
                "task", Map.of("description", "Confirmar", "reviewDate", "2027-01-15")));
        var read = reread(saved);
        assertThat(read.occurredAt()).isEqualTo(Instant.parse("2025-01-20T23:55:00Z"));
        assertThat(read.endedAt()).isEqualTo(Instant.parse("2025-01-21T00:05:00Z"));
        assertThat(read.durationMinutes()).isEqualTo(10L);
        assertThat(read.task().createdAt()).isBetween(beforeSave, Instant.now());
    }

    @Test
    void rejectsCallEndingBeforeStartOrInTheFuture() {
        for (String end : List.of("2025-01-20T09:59:00Z", Instant.now().plusSeconds(3600).toString())) {
            var input = callInput(Map.of("phoneNumber", "611000001", "contactName", "Ana", "reason", "OTHER",
                    "summary", "Consulta", "occurredAt", "2025-01-20T10:00:00Z", "endedAt", end));
            http.post().uri("/phone-calls").headers(h -> h.setBearerAuth("staff"))
                    .contentType(MediaType.APPLICATION_JSON).body(input).exchange().expectStatus().isBadRequest();
        }
    }

    @Test
    void inactiveCustomerCannotBeRegisteredAsNewContact() {
        var input = callInput(Map.of("phoneNumber", "666000000", "contactName", "Contacto",
                "reason", "EXISTING_ENGAGEMENT", "summary", "Llamada"));
        http.post().uri("/phone-calls").headers(h -> h.setBearerAuth("staff")).body(input)
                .exchange().expectStatus().isBadRequest();
    }

    @Test
    void existingCustomerIsFoundByFragmentAndLinkedToTheirOpenLetter() {
        http.get().uri("/phone-calls/customers?mobile=23").headers(h -> h.setBearerAuth("staff"))
                .exchange().expectStatus().isOk().expectBody().jsonPath("$[0].id").isEqualTo(CUSTOMER)
                .jsonPath("$[0].city").isEqualTo("Alcalá de Henares")
                .jsonPath("$[0].province").isEqualTo("MADRID");
        http.get().uri("/phone-calls/customers/" + CUSTOMER + "/engagements").headers(h -> h.setBearerAuth("staff"))
                .exchange().expectStatus().isOk().expectBody().jsonPath("$[0].procedureTitles[0]").isEqualTo("Herencia")
                .jsonPath("$[0].id").isEqualTo(LETTER)
                .jsonPath("$[0].length()").isEqualTo(2)
                .jsonPath("$[1]").doesNotExist();
        Instant now = Instant.ofEpochMilli(System.currentTimeMillis());
        Call read = reread(create(Map.of("phoneNumber", "666123666", "occurredAt", now.minusSeconds(3).toString(),
                "reason", "EXISTING_ENGAGEMENT", "summary", "Llama por la herencia")));
        assertThat(read.customer().getId()).hasToString(CUSTOMER);
        assertThat(read.engagement().getId()).hasToString(LETTER);
        assertThat(read.engagement().getProcedureTitles()).containsExactly("Herencia");
        Call second = create(Map.of("phoneNumber", "666123666", "engagementId", LETTER,
                "occurredAt", now.minusSeconds(2).toString(), "reason", "EXISTING_ENGAGEMENT", "summary", "Seguimiento"));
        Call latest = create(Map.of("phoneNumber", "666123666", "engagementId", LETTER,
                "occurredAt", now.minusSeconds(1).toString(), "reason", "EXISTING_ENGAGEMENT", "summary", "Seguimiento"));
        create(Map.of("phoneNumber", "611000001", "contactName", read.contactName(), "occurredAt", now.toString(),
                "reason", "OTHER", "summary", "Otro contacto con el mismo nombre"));
        http.get().uri("/phone-calls/customers/" + CUSTOMER + "/recent-calls").headers(h -> h.setBearerAuth("staff"))
                .exchange().expectStatus().isOk().expectBody(Call[].class).value(calls ->
                        assertThat(calls).extracting(Call::id).containsExactly(latest.id(), second.id()));
    }

    @Test
    void searchesByPartialContactNameAndInclusiveCallDate() {
        Call match = create(Map.of("phoneNumber", "611000001", "contactName", "Ana Prueba CRM",
                "occurredAt", "2026-01-20T00:00:00+01:00", "reason", "OTHER", "summary", "Consulta"));
        create(Map.of("phoneNumber", "611000002", "contactName", "Ana Prueba CRM",
                "occurredAt", "2026-01-19T23:59:00+01:00", "reason", "OTHER", "summary", "Consulta"));
        create(Map.of("phoneNumber", "611000003", "contactName", "Otro contacto",
                "occurredAt", "2026-01-21T09:00:00+01:00", "reason", "OTHER", "summary", "Consulta"));
        http.get().uri("/phone-calls?client=prueba&fromDate=2026-01-20").headers(h -> h.setBearerAuth("staff"))
                .exchange().expectStatus().isOk().expectBody(Call[].class).value(calls ->
                        assertThat(calls).extracting(Call::id).containsExactly(match.id()));
    }

    @Test
    void assignsFollowUpToEmployeeWhenRegisteringCall() {
        for (String mobile : List.of("6", "7")) {
            Map<String, String> followUp = new java.util.HashMap<>(Map.of("description", " Confirmar cita ", "reviewDate", "2027-01-15"));
            if (mobile.equals("7")) {
                followUp.put("assigneeMobile", mobile);
                followUp.put("dueDate", "2027-01-17");
            }
            Call call = reread(create(Map.of("phoneNumber", "611000001", "contactName", "Nuevo", "reason", "OTHER",
                    "summary", "Solicita cita", "task", followUp)));
            if (mobile.equals("7")) {
                assertThat(call.task()).isNull();
                continue;
            }
            assertThat(call.task().type()).isEqualTo("Llamada telefónica");
            assertThat(call.task().createdAt()).isEqualTo(call.endedAt());
            assertThat(call.task().description()).isEqualTo("Confirmar cita");
            assertThat(call.task().assignee().getMobile()).isEqualTo(mobile);
            assertThat(call.task().reviewDate()).hasToString("2027-01-15");
            assertThat(call.task().dueDate()).isEqualTo(mobile.equals("7") ? java.time.LocalDate.of(2027, 1, 17) : null);
        }
    }

    @Test
    void rejectsIncompleteFollowUpAndCustomerAsAssignee() {
        for (var followUp : List.of(Map.of("description", "Confirmar cita"), Map.of("description", " ", "reviewDate", "2027-01-15"),
                Map.of("description", "Confirmar cita", "reviewDate", "2027-01-15", "dueDate", "2027-01-14"),
                Map.of("description", "Confirmar cita", "assigneeMobile", "666123666", "reviewDate", "2027-01-15"))) {
            http.post().uri("/phone-calls").headers(h -> h.setBearerAuth("staff"))
                    .contentType(MediaType.APPLICATION_JSON).body(callInput(Map.of("phoneNumber", "611000001", "contactName", "Nuevo",
                            "reason", "OTHER", "summary", "Solicita cita", "task", followUp)))
                    .exchange().expectStatus().isBadRequest();
        }
    }

    @Test
    void rejectsPartialMobileAndUnrelatedLetter() {
        for (var body : List.of(
                Map.of("phoneNumber", "23", "contactName", "Nuevo", "reason", "OTHER", "summary", "Consulta"),
                Map.of("phoneNumber", "611000001", "reason", "OTHER", "summary", "Consulta"),
                Map.of("phoneNumber", "611000001", "contactName", "Nuevo", "engagementId", LETTER, "reason", "OTHER", "summary", "Consulta"),
                Map.of("phoneNumber", "666123666", "engagementId", EMPLOYEE,
                        "reason", "OTHER", "summary", "Consulta"))) {
            http.post().uri("/phone-calls").headers(h -> h.setBearerAuth("staff"))
                    .contentType(MediaType.APPLICATION_JSON).body(callInput(body)).exchange().expectStatus().isBadRequest();
        }
    }
}
