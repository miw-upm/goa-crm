package es.upm.api.functionaltests;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.annotation.DirtiesContext;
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
import es.upm.api.domain.model.external.EngagementSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.MediaType;

import static org.mockito.BDDMockito.given;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
abstract class CrmResourceTestSupport {
    static final String CUSTOMER = "00000000-0000-0000-0000-000000000001";
    static final String EMPLOYEE = "00000000-0000-0000-0000-000000000002";
    static final String LETTER = "00000000-0000-0000-0000-000000000003";
    static final String CUSTOMER_JSON = """
            {"id":"%s","firstName":"Ana","mobile":"666123666","role":"CUSTOMER","city":"Alcalá de Henares"}
            """.formatted(CUSTOMER);
    record Call(UUID id, String contactName, UserSnapshot customer, EngagementSnapshot engagement,
                        Instant occurredAt, Instant endedAt, Long durationMinutes, UserSnapshot handledBy, FollowUp followUp) {}
    private static HttpServer peers;

    @Autowired RestTestClient http;
    @MockitoBean JwtDecoder decoder;

    @DynamicPropertySource
    static void clients(DynamicPropertyRegistry registry) throws IOException {
        peers = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        peers.createContext("/", CrmResourceTestSupport::remote);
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

    TaskRow[] tasks(String status, String token) {
        return http.get().uri("/tasks?status=" + status).headers(h -> h.setBearerAuth(token)).exchange()
                .expectStatus().isOk().expectBody(TaskRow[].class).returnResult().getResponseBody();
    }

    Map<String, Object> callInput(Map<String, ?> fields) {
        Map<String, Object> input = new java.util.HashMap<>(fields);
        input.putIfAbsent("direction", "INCOMING");
        input.putIfAbsent("occurredAt", Instant.now().toString());
        return input;
    }

    Call create(Map<String,?> fields) {
        var input = callInput(fields);
        return http.post().uri("/phone-calls").headers(h -> h.setBearerAuth("staff"))
                .contentType(MediaType.APPLICATION_JSON).body(input).exchange().expectStatus().is2xxSuccessful()
                .expectBody(Call.class).returnResult().getResponseBody();
    }

    Call reread(Call saved) {
        Call[] recent = http.get().uri("/phone-calls").headers(h -> h.setBearerAuth("staff")).exchange().expectStatus().isOk()
                .expectBody(Call[].class).returnResult().getResponseBody();
        return java.util.Arrays.stream(recent)
                .filter(call -> saved.id().equals(call.id())).findFirst().orElseThrow();
    }
}
