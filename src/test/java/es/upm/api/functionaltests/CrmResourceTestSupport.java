package es.upm.api.functionaltests;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import es.upm.api.domain.model.Task;
import es.upm.api.domain.model.external.EngagementSnapshot;
import es.upm.api.domain.model.external.UserSnapshot;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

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
            {"id":"%s","firstName":"Ana","mobile":"666123666","role":"CUSTOMER","active":true,"city":"Alcalá de Henares","province":"MADRID"}
            """.formatted(CUSTOMER);
    private static HttpServer peers;
    @Autowired
    RestTestClient http;
    @MockitoBean
    JwtDecoder decoder;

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
        String json = remoteBody(exchange, path);
        send(exchange, json);
    }

    private static String remoteBody(HttpExchange exchange, String path) throws IOException {
        return switch (path) {
            case "/users/batch" -> {
                var ids = new tools.jackson.databind.ObjectMapper().readValue(exchange.getRequestBody(), UUID[].class);
                yield java.util.Arrays.stream(ids).map(id -> userBody("/users/" + id)).collect(java.util.stream.Collectors.joining(",", "[", "]"));
            }
            case "/users" -> {
                String query = java.net.URLDecoder.decode(exchange.getRequestURI().getQuery(),
                        StandardCharsets.UTF_8).toLowerCase(java.util.Locale.ROOT);
                if (!query.contains("role=customer") || !query.contains("active=true")) yield "[]";
                if (query.contains("cliente4")) yield "[{\"id\":\"aaaaaaaa-bbbb-cccc-dddd-eeeeffff0004\"}]";
                yield query.matches(".*(23|666|ana).*") ? "[" + CUSTOMER_JSON + "]" : "[]";
            }
            case "/engagement-letters/batch" -> """
                    [{"id":"%s","owner":{"id":"%s","firstName":"Ana","familyName":"Gil"},"procedureTitles":["Herencia","Otro"]}]
                    """.formatted(LETTER, CUSTOMER);
            case "/engagement-letters/" + LETTER, "/engagement-letters/aaaaaaaa-bbbb-cccc-dddd-eeeeffff0001" -> """
                    {"id":"%s","owner":{"id":"%s"},"legalProcedures":[{"title":"Herencia"}]}
                    """.formatted(path.substring(path.lastIndexOf('/') + 1), CUSTOMER);
            case "/engagement-letters" -> """
                    [{"id":"%s","owner":{"id":"%s"},"legalProcedures":[{"title":"Herencia"}]},
                     {"id":"%s","owner":{"id":"%s"},"legalProcedures":[{"title":"Otro asunto"}]}]
                    """.formatted(LETTER, CUSTOMER, EMPLOYEE, EMPLOYEE);
            default -> userBody(path);
        };
    }

    private static String userBody(String path) {
        return switch (path) {
            case "/users/aaaaaaaa-bbbb-cccc-dddd-eeeeffff0004" -> """
                    {"id":"aaaaaaaa-bbbb-cccc-dddd-eeeeffff0004","firstName":"cliente4","familyName":"Romero Navarro","mobile":"600000104","role":"CUSTOMER","active":true,"city":"Sevilla"}
                    """;
            case "/users/aaaaaaaa-bbbb-cccc-dddd-eeeeffff000c" -> """
                    {"id":"aaaaaaaa-bbbb-cccc-dddd-eeeeffff000c","firstName":"Admin6","mobile":"6","role":"ADMIN"}
                    """;
            case "/users/aaaaaaaa-bbbb-cccc-dddd-eeeeffff000f" -> """
                    {"id":"aaaaaaaa-bbbb-cccc-dddd-eeeeffff000f","firstName":"Operator1","mobile":"600000112","role":"OPERATOR"}
                    """;
            case "/users/" + CUSTOMER, "/users/666123666" -> CUSTOMER_JSON;
            case "/users/666000000" -> """
                    {"id":"00000000-0000-0000-0000-000000000008","mobile":"666000000","role":"CUSTOMER","active":false}
                    """;
            case "/users/6", "/users/" + EMPLOYEE -> """
                    {"id":"%s","mobile":"6","firstName":"Operadora","role":"OPERATOR","active":true}
                    """.formatted(EMPLOYEE);
            case "/users/7", "/users/00000000-0000-0000-0000-000000000007" -> """
                    {"id":"00000000-0000-0000-0000-000000000007","mobile":"7","firstName":"Letrada","role":"LAWYER","active":true}
                    """;
            default -> "";
        };
    }

    private static void send(HttpExchange exchange, String json) throws IOException {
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
        given(decoder.decode("manager")).willReturn(Jwt.withTokenValue("manager").header("alg", "RS256")
                .subject("6").claim("roles", "manager").build());
        given(decoder.decode("staff")).willReturn(Jwt.withTokenValue("staff").header("alg", "RS256")
                .subject("6").claim("roles", "operator").build());
    }

    Task[] tasks(String status, String token) {
        return http.get().uri("/tasks?status=" + status).headers(h -> h.setBearerAuth(token)).exchange()
                .expectStatus().isOk().expectBody(Task[].class).returnResult().getResponseBody();
    }

    Map<String, Object> callInput(Map<String, ?> fields) {
        Map<String, Object> input = new java.util.HashMap<>(fields);
        input.putIfAbsent("direction", "INCOMING");
        input.putIfAbsent("occurredAt", Instant.now().toString());
        return input;
    }

    Call create(Map<String, ?> fields) {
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

    record Call(UUID id, String contactName, String reason, UserSnapshot customer, EngagementSnapshot engagement,
                Instant occurredAt, Instant endedAt, Long durationMinutes, UserSnapshot handledBy, Task task) {
    }
}
