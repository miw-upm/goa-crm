package es.upm.api.functionaltests;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Map;

import es.upm.api.domain.model.TaskRow;
import es.upm.api.domain.model.DocumentRequest;
import java.time.Instant;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

class TaskResourceFT extends CrmResourceTestSupport {
    @Test
    void onlyAssigneeCanSeeAndResolvePendingFollowUp() {
        given(decoder.decode("lawyer")).willReturn(Jwt.withTokenValue("lawyer").header("alg","RS256")
                .subject("7").claim("roles","lawyer").build());
        Call call = create(Map.of("phoneNumber","611000001","contactName","Nuevo","reason","OTHER","summary","Consulta",
                "followUp",Map.of("task","Confirmar cita","assigneeMobile","7","followUpDate","2027-01-15")));
        String resolve = "/tasks/PHONE_CALL/" + call.id() + "/complete";
        assertThat(tasks("PENDING", "staff")).extracting(row -> row.origin().id()).doesNotContain(call.id());
        http.put().uri(resolve).headers(h -> h.setBearerAuth("staff")).exchange().expectStatus().isNotFound();
        assertThat(tasks("PENDING", "lawyer")).extracting(row -> row.origin().id()).contains(call.id());
        http.put().uri(resolve).headers(h -> h.setBearerAuth("lawyer")).exchange().expectStatus().isNoContent();
        assertThat(tasks("COMPLETED", "lawyer")).extracting(row -> row.origin().id()).contains(call.id());
        assertThat(tasks("ALL", "lawyer")).extracting(row -> row.origin().id()).contains(call.id());
        assertThat(tasks("ALL", "staff")).extracting(row -> row.origin().id()).doesNotContain(call.id());
        Instant closed = reread(call).followUp().resolvedAt();
        assertThat(closed).isNotNull();
        assertThat(tasks("PENDING", "lawyer")).extracting(row -> row.origin().id()).doesNotContain(call.id());
        http.put().uri(resolve).headers(h -> h.setBearerAuth("lawyer")).exchange().expectStatus().isNoContent();
        assertThat(reread(call).followUp().resolvedAt()).isEqualTo(closed);
    }

    @Test
    void documentRequestAndPhoneCallAppearInTheSameTaskList() {
        Call call = create(Map.of("phoneNumber","611000001","contactName","Nuevo","reason","OTHER","summary","Consulta",
                "direction","OUTGOING","followUp", Map.of("task","Llamar de nuevo","followUpDate","2027-01-16")));
        Map<String, Object> input = new java.util.HashMap<>(Map.of("customerId", CUSTOMER, "engagementId", LETTER,
                "documentName", "Nota simple", "requestedFrom", "Registro de la Propiedad",
                "followUp", Map.of("task", "Reclamar nota simple", "followUpDate", "2027-01-15")));
        var request = http.post().uri("/document-requests").headers(h -> h.setBearerAuth("staff"))
                .contentType(MediaType.APPLICATION_JSON).body(input).exchange().expectStatus().is2xxSuccessful()
                .expectBody(DocumentRequest.class).returnResult().getResponseBody();
        assertThat(request.customer().getId()).hasToString(CUSTOMER);
        assertThat(request.engagement().getId()).hasToString(LETTER);
        assertThat(request.requestedAt()).isNotNull();

        TaskRow[] rows = tasks("PENDING", "staff");
        assertThat(rows).filteredOn(row -> row.origin().id().equals(call.id()) || row.origin().id().equals(request.id()))
                .extracting(row -> row.origin().title()).containsExactly("Petición de documento oficial", "Llamada saliente");
        http.get().uri("/phone-calls/" + call.id()).headers(h -> h.setBearerAuth("staff")).exchange()
                .expectStatus().isOk().expectBody().jsonPath("$.summary").isEqualTo("Consulta");
        String complete = "/tasks/DOCUMENT_REQUEST/" + request.id() + "/complete";
        given(decoder.decode("lawyer")).willReturn(Jwt.withTokenValue("lawyer").header("alg","RS256")
                .subject("7").claim("roles","lawyer").build());
        assertThat(tasks("ALL","lawyer")).noneMatch(row -> row.origin().id().equals(request.id()));
        http.put().uri(complete).headers(h -> h.setBearerAuth("lawyer")).exchange().expectStatus().isNotFound();
        http.put().uri(complete).headers(h -> h.setBearerAuth("staff")).exchange().expectStatus().isNoContent();
        var received = http.get().uri("/document-requests/" + request.id()).headers(h -> h.setBearerAuth("staff")).exchange()
                .expectStatus().isOk().expectBody(DocumentRequest.class).returnResult().getResponseBody();
        assertThat(received.followUp().resolvedAt()).isNotNull();
        assertThat(tasks("PENDING","staff")).noneMatch(row -> row.origin().id().equals(request.id()));
        assertThat(tasks("COMPLETED","staff")).anyMatch(row -> row.origin().id().equals(request.id()));
        http.get().uri("/document-requests?status=COMPLETED").headers(h -> h.setBearerAuth("staff"))
                .exchange().expectStatus().isOk().expectBody().jsonPath("$[0].receivedAt").isNotEmpty();
    }

    @Test
    void teamTasksAreRestrictedAndFilterByStatusAndEmployee() {
        String adminId = "aaaaaaaa-bbbb-cccc-dddd-eeeeffff000c";
        for (String role : List.of("admin", "manager", "lawyer")) {
            given(decoder.decode(role)).willReturn(Jwt.withTokenValue(role).header("alg","RS256")
                    .subject("6").claim("roles",role).build());
        }
        for (String token : List.of("staff", "lawyer")) {
            http.get().uri("/tasks/team").headers(h -> h.setBearerAuth(token)).exchange().expectStatus().isUnauthorized();
        }
        for (String token : List.of("admin", "manager")) {
            http.get().uri("/tasks/team?status=ALL").headers(h -> h.setBearerAuth(token)).exchange()
                    .expectStatus().isOk().expectBody(TaskRow[].class).value(rows ->
                            assertThat(rows).extracting(row -> row.followUp().assignee().getMobile()).contains("6", "600000112"));
            http.get().uri("/tasks/team?employeeId=" + adminId).headers(h -> h.setBearerAuth(token)).exchange()
                    .expectStatus().isOk().expectBody(TaskRow[].class).value(rows -> {
                        assertThat(rows).hasSize(2).allMatch(row -> row.followUp().resolvedAt() == null);
                        assertThat(rows).allMatch(row -> row.followUp().assignee().getId().toString().equals(adminId));
                    });
            http.get().uri("/tasks/team?status=COMPLETED&employeeId=" + adminId).headers(h -> h.setBearerAuth(token))
                    .exchange().expectStatus().isOk().expectBody().jsonPath("$.length()").isEqualTo(0);
        }
    }

    @Test
    void supervisorsCanReassignPendingCallsAndDocuments() {
        var followUp = Map.of("task", "Confirmar", "followUpDate", "2027-01-15");
        Call call = create(Map.of("phoneNumber","611000001","contactName","Ana","reason","OTHER",
                "summary","Consulta","followUp", followUp));
        var document = http.post().uri("/document-requests").headers(h -> h.setBearerAuth("staff"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("customerId", CUSTOMER, "engagementId", LETTER,
                        "documentName", "Certificado", "requestedFrom", "Registro", "followUp", followUp))
                .exchange().expectStatus().is2xxSuccessful().expectBody(DocumentRequest.class).returnResult().getResponseBody();
        for (String token : List.of("admin", "manager", "lawyer")) {
            given(decoder.decode(token)).willReturn(Jwt.withTokenValue(token).header("alg","RS256")
                    .subject(token.equals("lawyer") ? "7" : "6").claim("roles",token).build());
        }
        for (var entry : Map.of("PHONE_CALL", call.id(), "DOCUMENT_REQUEST", document.id()).entrySet()) {
            String origin = entry.getKey() + "/" + entry.getValue();
            String path = "/tasks/team/" + origin + "/assignee?assigneeMobile=";
            for (String token : List.of("staff", "lawyer")) {
                http.put().uri(path + "7").headers(h -> h.setBearerAuth(token)).exchange().expectStatus().isUnauthorized();
            }
            http.put().uri(path + "666123666").headers(h -> h.setBearerAuth("admin")).exchange().expectStatus().isBadRequest();
            String supervisor = entry.getKey().equals("PHONE_CALL") ? "admin" : "manager";
            http.put().uri(path + "7").headers(h -> h.setBearerAuth(supervisor)).exchange().expectStatus().isNoContent();
            assertThat(tasks("PENDING", "staff")).noneMatch(row -> row.origin().id().equals(entry.getValue()));
            assertThat(tasks("PENDING", "lawyer")).anyMatch(row -> row.origin().id().equals(entry.getValue()));
            http.put().uri("/tasks/" + origin + "/complete").headers(h -> h.setBearerAuth("lawyer"))
                    .exchange().expectStatus().isNoContent();
            http.put().uri(path + "6").headers(h -> h.setBearerAuth(supervisor)).exchange().expectStatus().isNotFound();
        }
    }
}
