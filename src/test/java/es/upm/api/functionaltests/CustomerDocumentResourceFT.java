package es.upm.api.functionaltests;

import com.sun.net.httpserver.HttpServer;
import es.upm.api.domain.model.CustomerDocument;
import es.upm.api.adapter.out.crm.mongo.customerdocument.CustomerDocumentEntity;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import static org.mockito.BDDMockito.given;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.util.LinkedMultiValueMap;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class CustomerDocumentResourceFT extends CrmResourceTestSupport {
    private static final String DOCUMENTS = "/customer-documents";
    private static HttpServer support;

    @Autowired
    private MongoTemplate mongo;

    @AfterEach
    void removeStorageHandler() {
        support.removeContext("/documents");
    }

    @DynamicPropertySource
    static void storage(DynamicPropertyRegistry registry) throws IOException {
        support = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        support.start();
        registry.add("spring.cloud.openfeign.client.config.goa-support.url",
                () -> "http://127.0.0.1:" + support.getAddress().getPort());
    }

    @AfterAll
    static void closeStorage() {
        support.stop(0);
    }

    @Test
    void rejectsMissingExtensionBeforeStorage() {
        support.createContext("/documents", exchange -> {
            try (exchange) {
                exchange.sendResponseHeaders(500, -1);
            }
        });
        var form = new LinkedMultiValueMap<String, Object>();
        form.add("customerId", CUSTOMER);
        form.add("title", "Nota simple");
        form.add("summary", "Resumen");
        form.add("file", new ByteArrayResource(new byte[]{1}) {
            @Override
            public String getFilename() {
                return "sin-extension";
            }
        });
        http.post().uri(DOCUMENTS).headers(h -> h.setBearerAuth("staff"))
                .contentType(MediaType.MULTIPART_FORM_DATA).body(form).exchange().expectStatus().isBadRequest();
    }

    @ParameterizedTest
    @CsvSource({"pdf,application/pdf,inline,,",
            "XLSX,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet,attachment,'   ',",
            "docx,application/vnd.openxmlformats-officedocument.wordprocessingml.document,attachment,Partición Herencia,particion-herencia",
            "pdf,application/pdf,inline,herencia/ Partición Herencia /Año 2025,herencia/particion-herencia/ano-2025"})
    void createsListsAndReadsOriginalByStoredReference(String extension, String type, String disposition,
                                                       String folder, String expectedFolder) {
        String filename = "nota-simple-1248." + extension.toLowerCase(java.util.Locale.ROOT);
        String key = "clients/" + CUSTOMER + "/" + (expectedFolder == null ? "" : expectedFolder + "/") + filename;
        byte[] file = "original".getBytes(StandardCharsets.US_ASCII);
        var uploads = new java.util.concurrent.atomic.AtomicInteger();
        support.createContext("/documents", exchange -> {
            try (exchange) {
                if (!"Bearer staff".equals(exchange.getRequestHeaders().getFirst("Authorization"))) {
                    exchange.sendResponseHeaders(401, -1);
                    return;
                }
                byte[] result;
                if ("POST".equals(exchange.getRequestMethod())) {
                    String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                    if (!body.contains("name=\"fileReference\"") || !body.contains(key)
                            || !body.contains("name=\"file\"") || !body.contains("original") || !body.contains("filename=\"" + filename + "\"")) {
                        exchange.sendResponseHeaders(400, -1);
                        return;
                    }
                    if (uploads.incrementAndGet() > 1) {
                        exchange.sendResponseHeaders(409, -1);
                        return;
                    }
                    result = key.getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().set("Content-Type", "text/plain");
                } else {
                    if (!("fileReference=" + key).equals(URLDecoder.decode(exchange.getRequestURI().getRawQuery(), StandardCharsets.UTF_8))) {
                        exchange.sendResponseHeaders(404, -1);
                        return;
                    }
                    result = file;
                    exchange.getResponseHeaders().set("Content-Type", type);
                }
                exchange.sendResponseHeaders(200, result.length);
                exchange.getResponseBody().write(result);
            }
        });
        var form = new LinkedMultiValueMap<String, Object>();
        form.add("customerId", CUSTOMER);
        form.add("engagementId", LETTER);
        if (folder != null) {
            form.add("folder", folder);
        }
        form.add("title", "Nota simple 1248");
        form.add("summary", "**Protocolo:** 1248");
        form.add("file", new ByteArrayResource(file) {
            @Override
            public String getFilename() {
                return "scan-0002." + extension;
            }
        });
        var saved = http.post().uri(DOCUMENTS).headers(h -> h.setBearerAuth("staff"))
                .contentType(MediaType.MULTIPART_FORM_DATA).body(form).exchange().expectStatus().isOk()
                .expectBody(CustomerDocument.class).returnResult().getResponseBody();
        assertThat(saved.engagement().getId()).isEqualTo(UUID.fromString(LETTER));
        assertThat(saved.fileReference()).isEqualTo(key);
        assertThat(saved.folder()).isEqualTo(expectedFolder);
        if (expectedFolder != null) {
            String exact = DOCUMENTS + "?customerId=" + CUSTOMER + "&exactFolder=true&folder=";
            http.get().uri(exact + "particion").headers(h -> h.setBearerAuth("staff")).exchange()
                    .expectStatus().isOk().expectBody(CustomerDocument[].class)
                    .value(docs -> assertThat(docs).hasSize(0));
            http.get().uri(exact + expectedFolder).headers(h -> h.setBearerAuth("staff")).exchange()
                    .expectStatus().isOk().expectBody(CustomerDocument[].class)
                    .value(docs -> assertThat(docs).hasSize(1));
            http.get().uri(DOCUMENTS + "?folder={folder}", "PARTICIÓN HERENCIA").headers(h -> h.setBearerAuth("staff"))
                    .exchange().expectStatus().isOk().expectBody(CustomerDocument[].class)
                    .value(docs -> assertThat(docs).extracting(CustomerDocument::folder).containsExactly(expectedFolder));
        }
        http.get().uri(DOCUMENTS + "?customerId=" + CUSTOMER + "&folder=otra").headers(h -> h.setBearerAuth("staff"))
                .exchange().expectStatus().isOk().expectBody(CustomerDocument[].class).value(docs -> assertThat(docs).isEmpty());
        http.post().uri(DOCUMENTS).headers(h -> h.setBearerAuth("staff")).contentType(MediaType.MULTIPART_FORM_DATA)
                .body(form).exchange().expectStatus().isEqualTo(409);
        http.get().uri(DOCUMENTS + "?customerId=" + CUSTOMER).headers(h -> h.setBearerAuth("staff")).exchange()
                .expectStatus().isOk().expectBody(CustomerDocument[].class).value(docs -> {
                    assertThat(docs).hasSize(1);
                    var engagement = docs[0].engagement();
                    assertThat(engagement.getId()).isEqualTo(UUID.fromString(LETTER));
                    assertThat(engagement.getOwner().fullName()).isEqualTo("Ana Gil");
                    assertThat(engagement.getProcedureTitles()).containsExactly("Herencia", "Otro");
                    assertThat(docs[0].id()).isEqualTo(saved.id());
                    assertThat(docs[0].createdBy().getId().toString()).isEqualTo(EMPLOYEE);
                    assertThat(docs[0].summary()).isEqualTo("**Protocolo:** 1248");
                });
        http.get().uri(DOCUMENTS + "?title=IMPL").headers(h -> h.setBearerAuth("staff")).exchange()
                .expectStatus().isOk().expectBody(CustomerDocument[].class)
                .value(docs -> assertThat(docs).extracting(doc -> doc.customer().getId().toString()).containsExactly(CUSTOMER));
        for (String query : List.of("", "?title={blank}")) {
            http.get().uri(DOCUMENTS + query, "  ").headers(h -> h.setBearerAuth("staff")).exchange()
                    .expectStatus().isOk().expectBody(CustomerDocument[].class).value(docs -> assertThat(docs).isEmpty());
        }
        for (String filters : List.of("?engagementId=" + LETTER, "?summary=OTOCOLO", "?customerId=" + CUSTOMER + "&title=IMPL&summary=OTOCOLO")) {
            http.get().uri(DOCUMENTS + filters).headers(h -> h.setBearerAuth("staff")).exchange()
                    .expectStatus().isOk().expectBody(CustomerDocument[].class)
                    .value(docs -> assertThat(docs).extracting(CustomerDocument::id).contains(saved.id()));
        }
        http.get().uri(DOCUMENTS + "?customerId=" + CUSTOMER + "&title=IMPL&summary=.*").headers(h -> h.setBearerAuth("staff"))
                .exchange().expectStatus().isOk().expectBody(CustomerDocument[].class).value(docs -> assertThat(docs).isEmpty());
        String list = DOCUMENTS + "?customerId=" + CUSTOMER + "&title=";
        http.get().uri(list + "IMPL").headers(h -> h.setBearerAuth("staff")).exchange()
                .expectStatus().isOk().expectBody(CustomerDocument[].class)
                .value(docs -> assertThat(docs).extracting(CustomerDocument::id).containsExactly(saved.id()));
        http.get().uri(list + ".").headers(h -> h.setBearerAuth("staff")).exchange()
                .expectStatus().isOk().expectBody(CustomerDocument[].class).value(docs -> assertThat(docs).isEmpty());
        String path = DOCUMENTS + "/" + saved.id();
        for (String token : List.of("admin", "lawyer")) {
            given(decoder.decode(token)).willReturn(Jwt.withTokenValue(token).header("alg", "RS256")
                    .subject("6").claim("roles", token).build());
        }
        var original = mongo.findById(saved.id().toString(), CustomerDocumentEntity.class);
        for (String token : List.of("staff", "manager", "lawyer", "admin")) {
            String title = "Documento " + token;
            String summary = "Resumen editado por " + token;
            http.patch().uri(path).headers(h -> h.setBearerAuth(token)).contentType(MediaType.APPLICATION_JSON)
                    .body(java.util.Map.of("title", title, "summary", summary)).exchange().expectStatus().isNoContent();
            assertThat(mongo.findById(original.id(), CustomerDocumentEntity.class)).isEqualTo(
                    new CustomerDocumentEntity(original.id(), original.customerId(), original.engagementId(), title, summary,
                            expectedFolder, key, original.createdAt(), original.createdById()));
        }
        http.patch().uri(path).headers(h -> h.setBearerAuth("staff")).contentType(MediaType.APPLICATION_JSON)
                .body(java.util.Map.of("title", " ", "summary", "Resumen")).exchange().expectStatus().isBadRequest();
        for (String engagement : java.util.Arrays.asList(null, "aaaaaaaa-bbbb-cccc-dddd-eeeeffff0001")) {
            String body = """
                    {"title":"Documento editado","summary":"Resumen","engagementId":%s}
                    """.formatted(engagement == null ? "null" : "\"" + engagement + "\"");
            http.patch().uri(path).headers(h -> h.setBearerAuth("staff")).contentType(MediaType.APPLICATION_JSON)
                    .body(body).exchange().expectStatus().isNoContent();
            var updated = mongo.findById(original.id(), CustomerDocumentEntity.class);
            assertThat(updated.engagementId()).isEqualTo(engagement);
            assertThat(updated.fileReference()).isEqualTo(key);
        }
        http.get().uri(DOCUMENTS + "/" + saved.id() + "/content").headers(h -> h.setBearerAuth("staff")).exchange()
                .expectStatus().isOk().expectHeader().contentType(type)
                .expectHeader().value("Content-Disposition", value -> assertThat(value).startsWith(disposition).contains(filename))
                .expectBody(byte[].class).value(bytes -> assertThat(bytes).isEqualTo(file));
        mongo.remove(original);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Engagement Letters", "engagement-letters", "Engagement Letters/actas",
            "/una", "una/", "una//dos", "una/ /dos", "una/../dos", "una\\otra", ".."})
    void rejectsReservedOrInvalidFolder(String folder) {
        support.createContext("/documents", exchange -> exchange.sendResponseHeaders(500, -1));
        var form = new LinkedMultiValueMap<String, Object>();
        form.add("customerId", CUSTOMER);
        form.add("title", "Nota simple");
        form.add("summary", "Resumen");
        form.add("folder", folder);
        form.add("file", new ByteArrayResource(new byte[]{1}) {
            @Override
            public String getFilename() {
                return "nota.pdf";
            }
        });
        http.post().uri(DOCUMENTS).headers(h -> h.setBearerAuth("staff"))
                .contentType(MediaType.MULTIPART_FORM_DATA).body(form).exchange().expectStatus().isBadRequest();
    }

    @Test
    void suggestsOnlyDistinctFoldersOfSelectedCustomer() {
        support.createContext("/documents", exchange -> exchange.sendResponseHeaders(500, -1));
        var documents = new java.util.ArrayList<CustomerDocumentEntity>();
        try {
            for (String folder : java.util.Arrays.asList("ventas", "herencia", "ventas", null, "otra")) {
                String customer = "otra".equals(folder) ? UUID.randomUUID().toString() : CUSTOMER;
                documents.add(mongo.insert(new CustomerDocumentEntity(UUID.randomUUID().toString(), customer, null,
                        "Título", "Resumen", folder, "clients/archivo/titulo.pdf", Instant.now(), EMPLOYEE)));
            }
            http.get().uri(DOCUMENTS + "/folders?customerId=" + CUSTOMER).headers(h -> h.setBearerAuth("staff"))
                    .exchange().expectStatus().isOk().expectBody(String[].class)
                    .value(folders -> assertThat(folders).containsExactly("herencia", "ventas"));
        } finally {
            documents.forEach(mongo::remove);
        }
    }

    @Test
    void onlyAdminCanDeleteAndFailedStorageDeletePreservesDocument() {
        var document = mongo.insert(new CustomerDocumentEntity(UUID.randomUUID().toString(), CUSTOMER, null,
                "Título actual", "Resumen", null, "clients/archivo/titulo-original.pdf",
                Instant.parse("2026-01-01T10:00:00Z"), EMPLOYEE));
        var attempts = new AtomicInteger();
        support.createContext("/documents", exchange -> {
            try (exchange) {
                String query = URLDecoder.decode(exchange.getRequestURI().getRawQuery(), StandardCharsets.UTF_8);
                if (!"DELETE".equals(exchange.getRequestMethod()) || !query.equals("fileReference=" + document.fileReference())
                        || !"Bearer admin".equals(exchange.getRequestHeaders().getFirst("Authorization"))) {
                    exchange.sendResponseHeaders(400, -1);
                    return;
                }
                exchange.sendResponseHeaders(attempts.incrementAndGet() == 1 ? 502 : 204, -1);
            }
        });
        String path = DOCUMENTS + "/" + document.id();
        for (String token : List.of("admin", "lawyer")) {
            given(decoder.decode(token)).willReturn(Jwt.withTokenValue(token).header("alg", "RS256")
                    .subject("6").claim("roles", token).build());
        }
        for (String token : List.of("staff", "lawyer", "manager")) {
            http.delete().uri(path).headers(h -> h.setBearerAuth(token)).exchange().expectStatus().isUnauthorized();
        }
        assertThat(attempts.get()).isZero();

        http.delete().uri(path).headers(h -> h.setBearerAuth("admin")).exchange().expectStatus().isEqualTo(502);
        assertThat(attempts.get()).isOne();
        assertThat(mongo.findById(document.id(), CustomerDocumentEntity.class)).isEqualTo(document);

        http.delete().uri(path).headers(h -> h.setBearerAuth("admin")).exchange().expectStatus().isNoContent();
        assertThat(attempts.get()).isEqualTo(2);
        assertThat(mongo.findById(document.id(), CustomerDocumentEntity.class)).isNull();
    }
}
