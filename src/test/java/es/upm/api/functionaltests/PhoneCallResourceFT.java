package es.upm.api.functionaltests;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import es.upm.api.domain.model.FollowUp;
import es.upm.api.domain.model.TaskRow;
import es.upm.api.domain.model.DocumentRequest;
import es.upm.api.domain.model.external.EngagementSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
class PhoneCallResourceFT {
    private static final String CUSTOMER = "00000000-0000-0000-0000-000000000001";
    private static final String EMPLOYEE = "00000000-0000-0000-0000-000000000002";
    private static final String LETTER = "00000000-0000-0000-0000-000000000003";
    private static final String CUSTOMER_JSON = """
            {"id":"%s","firstName":"Ana","mobile":"666123666","role":"CUSTOMER","city":"Alcalá de Henares"}
            """.formatted(CUSTOMER);
    private record Call(UUID id, String contactName, UserSnapshot customer, EngagementSnapshot engagement,
                        Instant occurredAt, Instant endedAt, Long durationMinutes, UserSnapshot handledBy, FollowUp followUp) {}
    private static HttpServer peers;

    @Autowired private RestTestClient http;
    @MockitoBean private JwtDecoder decoder;

    @DynamicPropertySource
    static void clients(DynamicPropertyRegistry registry) throws IOException {
        peers = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        peers.createContext("/", PhoneCallResourceFT::remote);
        peers.start();
        String url = "http://127.0.0.1:" + peers.getAddress().getPort();
        registry.add("spring.cloud.openfeign.client.config.goa-user.url", () -> url);
        registry.add("spring.cloud.openfeign.client.config.goa-engagement.url", () -> url);
    }

    private static void remote(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String json = switch (path) {
            case "/users" -> "[" + CUSTOMER_JSON + "]";
            case "/users/" + CUSTOMER, "/users/666123666" -> CUSTOMER_JSON;
            case "/users/6" -> """
                    {"id":"%s","mobile":"6","firstName":"Operadora","role":"OPERATOR","active":true}
                    """.formatted(EMPLOYEE);
            case "/users/7" -> """
                    {"id":"00000000-0000-0000-0000-000000000007","mobile":"7","firstName":"Letrada","role":"LAWYER","active":true}
                    """;
            case "/engagement-letters" -> """
                    [{"id":"%s","owner":{"id":"%s"},"legalProcedures":[{"title":"Herencia"}]},
                     {"id":"%s","owner":{"id":"%s"},"legalProcedures":[{"title":"Otro asunto"}]}]
                    """.formatted(LETTER, CUSTOMER, EMPLOYEE, EMPLOYEE);
            default -> "";
        };
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        int status = List.of("Bearer staff", "Bearer lawyer", "Bearer admin", "Bearer manager").contains(exchange.getRequestHeaders().getFirst("Authorization")) ? 200 : 401;
        exchange.sendResponseHeaders(json.isEmpty() ? 404 : status, body.length);
        try (var stream = exchange.getResponseBody()) {
            stream.write(body);
        }
    }

    @AfterAll
    static void closePeers() {
        peers.stop(0);
    }

    @BeforeEach
    void employeeJwt() {
        given(decoder.decode("staff")).willReturn(Jwt.withTokenValue("staff").header("alg","RS256")
                .subject("6").claim("roles","operator").build());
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
        Call read = reread(create(Map.of("phoneNumber","666123666","customerId",CUSTOMER,
                "engagementId",LETTER,"reason","EXISTING_ENGAGEMENT","summary","Llama por la herencia")));
        assertThat(read.customer().getId()).hasToString(CUSTOMER);
        assertThat(read.engagement().getId()).hasToString(LETTER);
        assertThat(read.engagement().getProcedureTitles()).containsExactly("Herencia");
        var input = Map.of("phoneNumber", "666123666", "customerId", CUSTOMER, "engagementId", LETTER,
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
            assertThat(call.followUp().task()).isEqualTo("Confirmar cita");
            assertThat(call.followUp().assignee().getMobile()).isEqualTo(mobile);
            assertThat(call.followUp().followUpDate()).hasToString("2027-01-15");
            assertThat(call.followUp().dueDate()).isEqualTo(mobile.equals("7") ? java.time.LocalDate.of(2027, 1, 17) : null);
        }
    }

    @Test
    void rejectsIncompleteFollowUpAndCustomerAsAssignee() {
        for (var followUp : List.of(Map.of("task","Confirmar cita"), Map.of("task"," ", "followUpDate","2027-01-15"),
                Map.of("task","Confirmar cita","assigneeMobile","666123666","followUpDate","2027-01-15"))) {
            http.post().uri("/phone-calls").headers(h -> h.setBearerAuth("staff"))
                    .contentType(MediaType.APPLICATION_JSON).body(Map.of("phoneNumber","611000001","contactName","Nuevo",
                            "reason","OTHER","summary","Solicita cita","followUp",followUp))
                    .exchange().expectStatus().isBadRequest();
        }
    }

    @Test
    void rejectsPartialMobileAndUnrelatedLetter() {
        for (var body : List.of(
                Map.of("phoneNumber","23","contactName","Nuevo","reason","OTHER","summary","Consulta"),
                Map.of("phoneNumber","666123666","customerId",CUSTOMER,"engagementId",EMPLOYEE,
                        "reason","OTHER","summary","Consulta"))) {
            http.post().uri("/phone-calls").headers(h -> h.setBearerAuth("staff"))
                    .contentType(MediaType.APPLICATION_JSON).body(body).exchange().expectStatus().isBadRequest();
        }
    }

    @Test
    void onlyAssigneeCanSeeAndResolvePendingFollowUp() {
        given(decoder.decode("lawyer")).willReturn(Jwt.withTokenValue("lawyer").header("alg","RS256")
                .subject("7").claim("roles","lawyer").build());
        Call call = create(Map.of("phoneNumber","611000001","contactName","Nuevo","reason","OTHER","summary","Consulta",
                "followUp",Map.of("task","Confirmar cita","assigneeMobile","7","followUpDate","2027-01-15")));
        String resolve = "/phone-calls/" + call.id() + "/follow-up/resolve";
        assertThat(pending("staff")).extracting(Call::id).doesNotContain(call.id());
        http.put().uri(resolve).headers(h -> h.setBearerAuth("staff")).exchange().expectStatus().isNotFound();
        assertThat(pending("lawyer")).extracting(Call::id).contains(call.id());
        http.put().uri(resolve).headers(h -> h.setBearerAuth("lawyer")).exchange().expectStatus().isNoContent();
        assertThat(followUps("lawyer", "?status=COMPLETED")).extracting(Call::id).contains(call.id());
        assertThat(followUps("lawyer", "?status=ALL")).extracting(Call::id).contains(call.id());
        assertThat(followUps("staff", "?status=ALL")).extracting(Call::id).doesNotContain(call.id());
        Instant closed = reread(call).followUp().resolvedAt();
        assertThat(closed).isNotNull();
        assertThat(pending("lawyer")).extracting(Call::id).doesNotContain(call.id());
        http.put().uri(resolve).headers(h -> h.setBearerAuth("lawyer")).exchange().expectStatus().isNoContent();
        assertThat(reread(call).followUp().resolvedAt()).isEqualTo(closed);
    }

    private Call[] pending(String token) {
        return followUps(token, "");
    }

    private Call[] followUps(String token, String query) {
        return http.get().uri("/phone-calls/pending" + query).headers(h -> h.setBearerAuth(token)).exchange()
                .expectStatus().isOk().expectBody(Call[].class).returnResult().getResponseBody();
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
        input.put("engagementId", EMPLOYEE);
        http.post().uri("/document-requests").headers(h -> h.setBearerAuth("staff"))
                .contentType(MediaType.APPLICATION_JSON).body(input).exchange().expectStatus().isBadRequest();
    }

    @Test
    void filterPendingDocumentsByCustomerNameAndSurname() {
        http.get().uri("/document-requests?status=PENDING&client={client}", "CLIEnte4 rom")
                .headers(h -> h.setBearerAuth("staff")).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.length()").isEqualTo(1).jsonPath("$[0].documentName").isEqualTo("Nota simple");
        http.get().uri("/document-requests?status=PENDING&client={client}", "Sin coincidencias")
                .headers(h -> h.setBearerAuth("staff")).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.length()").isEqualTo(0);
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

    private TaskRow[] tasks(String status, String token) {
        return http.get().uri("/tasks?status=" + status).headers(h -> h.setBearerAuth(token)).exchange()
                .expectStatus().isOk().expectBody(TaskRow[].class).returnResult().getResponseBody();
    }

    private Call create(Map<String,?> input) {
        return http.post().uri("/phone-calls").headers(h -> h.setBearerAuth("staff"))
                .contentType(MediaType.APPLICATION_JSON).body(input).exchange().expectStatus().is2xxSuccessful()
                .expectBody(Call.class).returnResult().getResponseBody();
    }

    private Call reread(Call saved) {
        Call[] recent = http.get().uri("/phone-calls").headers(h -> h.setBearerAuth("staff")).exchange().expectStatus().isOk()
                .expectBody(Call[].class).returnResult().getResponseBody();
        return java.util.Arrays.stream(recent)
                .filter(call -> saved.id().equals(call.id())).findFirst().orElseThrow();
    }
}
