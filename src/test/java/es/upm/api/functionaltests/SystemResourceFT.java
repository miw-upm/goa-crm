package es.upm.api.functionaltests;

import es.upm.api.adapter.in.resources.SystemResource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
class SystemResourceFT {
    @Autowired
    private RestTestClient restTestClient;

    @Test
    void testReadBadge() {
        this.restTestClient.get().uri(SystemResource.SYSTEM + SystemResource.VERSION_BADGE)
                .exchange()
                .expectStatus().isOk()
                .expectHeader().contentTypeCompatibleWith(MediaType.valueOf("image/svg+xml"))
                .expectBody(String.class).value(body -> assertThat(body).startsWith("<svg"));
    }

    @Test
    void testReadInfo() {
        this.restTestClient.get().uri(SystemResource.SYSTEM)
                .exchange()
                .expectStatus().isOk()
                .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_JSON)
                .expectBody()
                .jsonPath("$.version").value((String version) -> assertThat(version).startsWith("goa-crm::"))
                .jsonPath("$.timestamp").isNotEmpty();
    }
}
