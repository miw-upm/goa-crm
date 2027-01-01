package es.upm.api.functionaltests;

import es.upm.api.domain.model.Task;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

class TaskResourceFT extends CrmResourceTestSupport {
    @Test
    void onlyAssigneeCanSeeAndResolvePendingFollowUp() {
        given(decoder.decode("lawyer")).willReturn(Jwt.withTokenValue("lawyer").header("alg", "RS256")
                .subject("7").claim("roles", "lawyer").build());
        Call call = create(Map.of("phoneNumber", "611000001", "contactName", "Nuevo", "reason", "OTHER", "summary", "Consulta",
                "task", Map.of("description", "Confirmar cita", "assigneeMobile", "7", "reviewDate", "2027-01-15")));
        String resolve = "/tasks/" + call.task().id() + "/complete";
        assertThat(tasks("PENDING", "staff")).extracting(row -> row.id()).doesNotContain(call.task().id());
        http.put().uri(resolve).headers(h -> h.setBearerAuth("staff")).exchange().expectStatus().isNotFound();
        assertThat(tasks("PENDING", "lawyer")).extracting(row -> row.id()).contains(call.task().id());
        http.put().uri(resolve).headers(h -> h.setBearerAuth("lawyer")).exchange().expectStatus().isNoContent();
        assertThat(tasks("COMPLETED", "lawyer")).extracting(row -> row.id()).contains(call.task().id());
        assertThat(tasks("ALL", "lawyer")).extracting(row -> row.id()).contains(call.task().id());
        assertThat(tasks("ALL", "staff")).extracting(row -> row.id()).doesNotContain(call.task().id());
        assertThat(reread(call).task()).isNull();
        http.get().uri("/work-tasks/" + call.task().id()).headers(h -> h.setBearerAuth("staff"))
                .exchange().expectStatus().isUnauthorized();
        http.get().uri("/phone-calls?taskId=" + call.task().id()).headers(h -> h.setBearerAuth("staff"))
                .exchange().expectStatus().isOk().expectBody().jsonPath("$.length()").isEqualTo(0);
        Instant closed = tasks("COMPLETED", "lawyer")[0].resolvedAt();
        assertThat(closed).isNotNull();
        assertThat(tasks("PENDING", "lawyer")).extracting(row -> row.id()).doesNotContain(call.task().id());
        http.put().uri(resolve).headers(h -> h.setBearerAuth("lawyer")).exchange().expectStatus().isNoContent();
        assertThat(tasks("COMPLETED", "lawyer")[0].resolvedAt()).isEqualTo(closed);
    }

    @Test
    void assigneeCanEditAndTransferTheTask() {
        given(decoder.decode("lawyer")).willReturn(Jwt.withTokenValue("lawyer").header("alg", "RS256")
                .subject("7").claim("roles", "lawyer").build());
        var call = create(Map.of("phoneNumber", "611000001", "contactName", "Ana", "reason", "OTHER",
                "summary", "Consulta", "task", Map.of("description", "Confirmar", "reviewDate", "2027-01-15")));
        var url = "/tasks/" + call.task().id();
        var input = Map.of("fields", Map.of("type", "Llamada", "description", "Revisar", "priority", "NORMAL",
                "reviewDate", "2027-01-16", "assigneeMobile", "7"));
        http.put().uri(url).headers(h -> h.setBearerAuth("lawyer")).contentType(MediaType.APPLICATION_JSON)
                .body(input).exchange().expectStatus().isNotFound();
        for (String token : List.of("staff", "lawyer")) {
            http.put().uri(url).headers(h -> h.setBearerAuth(token)).contentType(MediaType.APPLICATION_JSON)
                    .body(input).exchange().expectStatus().isNoContent();
        }
        http.put().uri(url).headers(h -> h.setBearerAuth("staff")).contentType(MediaType.APPLICATION_JSON)
                .body(input).exchange().expectStatus().isNotFound();
        assertThat(tasks("PENDING", "lawyer")).anyMatch(task -> task.id().equals(call.task().id())
                && task.description().equals("Revisar"));
    }

    @Test
    void workTaskAndPhoneCallAppearInTheSameTaskList() {
        Call call = create(Map.of("phoneNumber", "611000001", "contactName", "Nuevo", "reason", "OTHER", "summary", "Consulta",
                "direction", "OUTGOING", "task", Map.of("description", "Llamar de nuevo", "reviewDate", "2027-01-16")));
        Map<String, Object> input = new java.util.HashMap<>(Map.of("customerId", CUSTOMER, "engagementId", LETTER,
                "type", "Documento", "description", "Reclamar nota simple", "reviewDate", "2027-01-15"));
        input.put("folder", "Recurso de apelación");
        var request = http.post().uri("/work-tasks").headers(h -> h.setBearerAuth("staff"))
                .contentType(MediaType.APPLICATION_JSON).body(input).exchange().expectStatus().is2xxSuccessful()
                .expectBody(Task.class).returnResult().getResponseBody();
        assertThat(request.customer().getId()).hasToString(CUSTOMER);
        assertThat(request.engagement().getId()).hasToString(LETTER);
        assertThat(request.createdAt()).isNotNull();
        assertThat(request.folder()).isEqualTo("recurso-de-apelacion");
        assertThat(call.task().folder()).isNull();

        Task[] rows = tasks("PENDING", "staff");
        assertThat(rows).filteredOn(row -> row.id().equals(call.task().id()) || row.id().equals(request.id()))
                .extracting(row -> row.type()).containsExactly("Documento", "Llamada telefónica");
        http.get().uri("/phone-calls?taskId=" + call.task().id()).headers(h -> h.setBearerAuth("staff")).exchange()
                .expectStatus().isOk().expectBody().jsonPath("$[0].summary").isEqualTo("Consulta");
        String complete = "/tasks/" + request.id() + "/complete";
        given(decoder.decode("lawyer")).willReturn(Jwt.withTokenValue("lawyer").header("alg", "RS256")
                .subject("7").claim("roles", "lawyer").build());
        assertThat(tasks("ALL", "lawyer")).noneMatch(row -> row.id().equals(request.id()));
        http.put().uri(complete).headers(h -> h.setBearerAuth("lawyer")).exchange().expectStatus().isNotFound();
        http.put().uri(complete).headers(h -> h.setBearerAuth("staff")).exchange().expectStatus().isNoContent();
        var received = http.get().uri("/work-tasks/" + request.id()).headers(h -> h.setBearerAuth("staff")).exchange()
                .expectStatus().isOk().expectBody(Task.class).returnResult().getResponseBody();
        assertThat(received.resolvedAt()).isNotNull();
        assertThat(received.folder()).isEqualTo("recurso-de-apelacion");
        assertThat(tasks("PENDING", "staff")).noneMatch(row -> row.id().equals(request.id()));
        assertThat(tasks("COMPLETED", "staff")).anyMatch(row -> row.id().equals(request.id()));
        http.get().uri("/tasks?status=COMPLETED").headers(h -> h.setBearerAuth("staff"))
                .exchange().expectStatus().isOk().expectBody().jsonPath("$[0].resolvedAt").isNotEmpty();
    }

    @Test
    void assignsAndClearsFolderOnExistingTask() {
        var fields = new java.util.HashMap<>(Map.of("customerId", CUSTOMER, "engagementId", LETTER,
                "type", "Documento", "description", "Revisar", "reviewDate", "2027-01-15"));
        Task task = http.post().uri("/work-tasks").headers(h -> h.setBearerAuth("staff"))
                .contentType(MediaType.APPLICATION_JSON).body(fields).exchange().expectStatus().is2xxSuccessful()
                .expectBody(Task.class).returnResult().getResponseBody();
        assertThat(task.folder()).isNull();
        fields.put("assigneeMobile", task.assignee().getMobile());
        for (String folder : List.of("recurso", "recurso/documentos/anexos", "")) {
            fields.put("folder", folder);
            http.put().uri("/tasks/" + task.id()).headers(h -> h.setBearerAuth("staff"))
                    .contentType(MediaType.APPLICATION_JSON).body(Map.of("fields", fields))
                    .exchange().expectStatus().isNoContent();
            assertThat(tasks("PENDING", "staff")).filteredOn(row -> row.id().equals(task.id())).singleElement()
                    .extracting(Task::folder).isEqualTo(folder.isEmpty() ? null : folder);
        }
    }

    @Test
    void rejectsFolderWithoutCustomerOrWithReservedName() {
        var fields = new java.util.HashMap<>(Map.of("type", "Recurso", "description", "Revisar",
                "reviewDate", "2027-01-15", "folder", "recurso"));
        http.post().uri("/work-tasks").headers(h -> h.setBearerAuth("staff"))
                .contentType(MediaType.APPLICATION_JSON).body(fields).exchange().expectStatus().isBadRequest();
        fields.put("customerId", CUSTOMER);
        fields.put("engagementId", LETTER);
        fields.put("folder", "engagement-letters");
        http.post().uri("/work-tasks").headers(h -> h.setBearerAuth("staff"))
                .contentType(MediaType.APPLICATION_JSON).body(fields).exchange().expectStatus().isBadRequest();
    }

    @Test
    void teamTasksAreRestrictedAndFilterByStatusAndEmployee() {
        String adminId = "aaaaaaaa-bbbb-cccc-dddd-eeeeffff000c";
        for (String role : List.of("admin", "manager", "lawyer")) {
            given(decoder.decode(role)).willReturn(Jwt.withTokenValue(role).header("alg", "RS256")
                    .subject("6").claim("roles", role).build());
        }
        for (String token : List.of("staff", "lawyer")) {
            http.get().uri("/tasks/team").headers(h -> h.setBearerAuth(token)).exchange().expectStatus().isUnauthorized();
        }
        for (String token : List.of("admin", "manager")) {
            http.get().uri("/tasks/team?status=ALL").headers(h -> h.setBearerAuth(token)).exchange()
                    .expectStatus().isOk().expectBody(Task[].class).value(rows ->
                            assertThat(rows).extracting(row -> row.assignee().getMobile()).contains("6", "600000112"));
            http.get().uri("/tasks/team?employeeId=" + adminId).headers(h -> h.setBearerAuth(token)).exchange()
                    .expectStatus().isOk().expectBody(Task[].class).value(rows -> {
                        assertThat(rows).hasSize(2).allMatch(row -> row.resolvedAt() == null);
                        assertThat(rows).allMatch(row -> row.assignee().getId().toString().equals(adminId));
                    });
            http.get().uri("/tasks/team?status=COMPLETED&employeeId=" + adminId).headers(h -> h.setBearerAuth(token))
                    .exchange().expectStatus().isOk().expectBody().jsonPath("$.length()").isEqualTo(0);
        }
    }

    @Test
    void supervisorsCanReassignPendingCallsAndDocuments() {
        var followUp = Map.of("description", "Confirmar", "reviewDate", "2027-01-15");
        Call call = create(Map.of("phoneNumber", "611000001", "contactName", "Ana", "reason", "OTHER",
                "summary", "Consulta", "task", followUp));
        var document = http.post().uri("/work-tasks").headers(h -> h.setBearerAuth("staff"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("customerId", CUSTOMER, "engagementId", LETTER,
                        "type", "Documento", "description", "Confirmar", "reviewDate", "2027-01-15"))
                .exchange().expectStatus().is2xxSuccessful().expectBody(Task.class).returnResult().getResponseBody();
        for (String token : List.of("admin", "manager", "lawyer")) {
            given(decoder.decode(token)).willReturn(Jwt.withTokenValue(token).header("alg", "RS256")
                    .subject(token.equals("lawyer") ? "7" : "6").claim("roles", token).build());
        }
        for (var entry : Map.of("PHONE_CALL", call.task().id(), "WORK_TASK", document.id()).entrySet()) {
            String origin = entry.getValue().toString();
            String path = "/tasks/team/" + origin + "/assignee?assigneeMobile=";
            for (String token : List.of("staff", "lawyer")) {
                http.put().uri(path + "7").headers(h -> h.setBearerAuth(token)).exchange().expectStatus().isUnauthorized();
            }
            http.put().uri(path + "666123666").headers(h -> h.setBearerAuth("admin")).exchange().expectStatus().isBadRequest();
            String supervisor = entry.getKey().equals("PHONE_CALL") ? "admin" : "manager";
            http.put().uri(path + "7").headers(h -> h.setBearerAuth(supervisor)).exchange().expectStatus().isNoContent();
            assertThat(tasks("PENDING", "staff")).noneMatch(row -> row.id().equals(entry.getValue()));
            assertThat(tasks("PENDING", "lawyer")).anyMatch(row -> row.id().equals(entry.getValue()));
            http.put().uri("/tasks/" + origin + "/complete").headers(h -> h.setBearerAuth("lawyer"))
                    .exchange().expectStatus().isNoContent();
            var fields = Map.of("type", "Recurso", "description", "Preparar recurso", "priority", "HIGH",
                    "assigneeMobile", "7", "reviewDate", "2027-02-01", "dueDate", "2027-02-03");
            var url = "/tasks/team/" + origin;
            for (String token : List.of("staff", "lawyer")) {
                http.put().uri(url).headers(h -> h.setBearerAuth(token)).contentType(MediaType.APPLICATION_JSON)
                        .body(Map.of("fields", fields)).exchange().expectStatus().isUnauthorized();
            }
            var before = java.util.Arrays.stream(tasks("COMPLETED", "lawyer"))
                    .filter(row -> row.id().equals(entry.getValue())).findFirst().orElseThrow();
            var closedAt = before.createdAt().plusSeconds(5);
            http.put().uri(url).headers(h -> h.setBearerAuth(supervisor)).contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("fields", fields, "resolvedAt", closedAt.toString(), "createdAt", Instant.EPOCH.toString()))
                    .exchange().expectStatus().isNoContent();
            var edited = java.util.Arrays.stream(tasks("COMPLETED", "lawyer"))
                    .filter(row -> row.id().equals(entry.getValue())).findFirst().orElseThrow();
            assertThat(edited.createdAt()).isEqualTo(before.createdAt());
            assertThat(edited.id()).isEqualTo(before.id());
            assertThat(edited.description()).isEqualTo("Preparar recurso");
            assertThat(edited.type()).isEqualTo("Recurso");
            assertThat(edited.resolvedAt()).isEqualTo(closedAt);
            http.put().uri(path + "6").headers(h -> h.setBearerAuth(supervisor)).exchange().expectStatus().isNotFound();
        }
    }
}
