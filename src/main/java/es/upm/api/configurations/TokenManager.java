package es.upm.api.configurations;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;

@Component
public class TokenManager {
    public static final String SCOPE_PROFILE = "profile";
    public static final String ROLE_URL_TOKEN = "url_token";
    private final String apiClientId;
    private final String apiClientSecret;
    private final String tokenUri;
    private final RestClient restClient = RestClient.create();

    private String token;
    private Instant expiry;

    public TokenManager(@Value("${app.oauth2.api-client-id}") String apiClientId,
                        @Value("${app.oauth2.api-client-secret}") String apiClientSecret,
                        @Value("${app.oauth2.token-uri}") String tokenUri
    ) {
        this.apiClientId = apiClientId;
        this.apiClientSecret = apiClientSecret;
        this.tokenUri = tokenUri;
        this.token = null;
    }

    private void obtainAccessToken() {
        MultiValueMap<String, String> credentialsBody = new LinkedMultiValueMap<>();
        credentialsBody.add("grant_type", "client_credentials");
        credentialsBody.add("scope", SCOPE_PROFILE);
        credentialsBody.add("role", ROLE_URL_TOKEN);

        Map<?, ?> responseBody = Objects.requireNonNull(this.restClient.post()
                .uri(this.tokenUri)
                .headers(headers -> headers.setBasicAuth(this.apiClientId, this.apiClientSecret, StandardCharsets.UTF_8))
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(credentialsBody)
                .retrieve()
                .body(Map.class));
        this.token = responseBody.get("access_token").toString();
        this.expiry = Instant.now().plusSeconds(Long.parseLong(responseBody.get("expires_in").toString()));
    }

    public synchronized String getToken() {
        if (token == null || Instant.now().isAfter(expiry.minus(Duration.ofMinutes(1)))) {
            this.obtainAccessToken();
        }
        return token;
    }
}
