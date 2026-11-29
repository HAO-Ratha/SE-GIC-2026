package edu.itc.shop.web;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import edu.itc.shop.config.JwtConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "JWT_SECRET=integration-test-only-signing-key-48-characters",
        "shop.seed.customer-password=Test-alice-123"
})
class AuthFlowIT {

    @LocalServerPort int port;
    @Autowired JwtEncoder encoder;
    @Autowired JwtDecoder decoder;
    @Autowired JsonMapper json;
    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    void logsInAccessesOrdersAndRejectsExpiredTokens() throws Exception {
        var login = login("Test-alice-123");
        assertThat(login.statusCode()).isEqualTo(200);
        assertThat(login.headers().firstValue("Set-Cookie")).isEmpty();
        var body = json.readTree(login.body());
        assertThat(body.get("tokenType").asString()).isEqualTo("Bearer");
        assertThat(body.get("expiresIn").asLong()).isEqualTo(900);
        String token = body.get("token").asString();
        var decoded = decoder.decode(token);
        assertThat(decoded.getHeaders()).containsEntry("alg", "HS256");
        assertThat(decoded.getSubject()).isEqualTo("alice");
        assertThat(decoded.getClaimAsString("iss")).isEqualTo(JwtConfig.ISSUER);
        assertThat(decoded.getClaimAsStringList("roles")).containsExactly("ROLE_CUSTOMER");
        assertThat(decoded.getId()).isNotBlank();

        var orders = orders(token);
        assertThat(orders.statusCode()).isEqualTo(200);
        assertThat(orders.headers().firstValue("Set-Cookie")).isEmpty();

        Instant now = Instant.now();
        var past = JwtClaimsSet.builder().issuer(JwtConfig.ISSUER).subject("alice")
                .issuedAt(now.minusSeconds(900)).expiresAt(now.minusSeconds(120))
                .claim("roles", List.of("ROLE_CUSTOMER")).build();
        String expired = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), past))
                .getTokenValue();
        var rejected = orders(expired);
        assertThat(rejected.statusCode()).isEqualTo(401);
        assertThat(rejected.headers().firstValue("WWW-Authenticate")).contains("Bearer error=\"invalid_token\"");
        assertThat(rejected.headers().firstValue("Content-Type")).contains("application/problem+json");
        assertThat(json.readTree(rejected.body()).get("detail").asString()).contains("expired");

        var badLogin = login("incorrect");
        assertThat(badLogin.statusCode()).isEqualTo(401);
        assertThat(json.readTree(badLogin.body()).get("detail").asString()).isEqualTo("Bad credentials");
    }

    private HttpResponse<String> login(String password) throws Exception {
        return http.send(HttpRequest.newBuilder(endpoint("/api/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        json.writeValueAsString(Map.of("username", "alice", "password", password))))
                .build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> orders(String token) throws Exception {
        return http.send(HttpRequest.newBuilder(endpoint("/api/orders"))
                .header("Authorization", "Bearer " + token).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI endpoint(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
