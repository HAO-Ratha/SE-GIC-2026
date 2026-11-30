package edu.itc.shop.web;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.StreamSupport;

import edu.itc.shop.domain.AuditType;
import edu.itc.shop.repository.UserAccountRepository;
import edu.itc.shop.service.AuditService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:challenge-it",
        "shop.seed.admin-password=Test-admin-123",
        "shop.seed.customer-password=Test-alice-123"
})
class AuthLifecycleIT {

    @LocalServerPort int port;
    @Autowired JsonMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserAccountRepository users;
    @Autowired AuditService audit;
    @Autowired PlatformTransactionManager transactions;
    @Autowired TestClock clock;

    private static final String CUSTOMER_PASSWORD = "Customer-test-123";
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    @BeforeEach
    void advancePastPreviousRateWindow() {
        clock.advance(Duration.ofMinutes(1));
    }

    @Test
    void rotatesHashesAndRevokesTheWholeFamilyOnReuse() throws Exception {
        JsonNode original = signIn("alice", "Test-alice-123");
        assertThat(get("/api/orders", access(original)).statusCode()).isEqualTo(200);

        String raw = refresh(original);
        assertThat(raw).matches("[A-Za-z0-9_-]{43}");
        assertThat(Base64.getUrlDecoder().decode(raw)).hasSize(32);
        assertThat(original.get("refreshExpiresIn").asLong()).isEqualTo(604800);
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(raw.getBytes(StandardCharsets.UTF_8)));
        assertThat(jdbc.queryForObject("select count(*) from refresh_tokens where token_hash = ?", Integer.class, hash))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from refresh_tokens where token_hash = ?", Integer.class, raw))
                .isZero();

        var refreshed = refreshRequest(raw);
        assertThat(refreshed.statusCode()).isEqualTo(200);
        JsonNode next = json.readTree(refreshed.body());
        assertThat(refresh(next)).isNotEqualTo(raw);
        assertThat(access(next)).isNotEqualTo(access(original));
        assertThat(get("/api/orders", access(next)).statusCode()).isEqualTo(200);

        assertInvalidRefresh(refreshRequest(raw));
        assertInvalidRefresh(refreshRequest(refresh(next)));
        assertThat(jdbc.queryForObject("""
                select count(*) from refresh_tokens
                where family_id = (select family_id from refresh_tokens where token_hash = ?)
                    and revoked_at is null
                """, Integer.class, hash)).isZero();
        assertThat(auditTypes("alice")).contains("LOGIN_OK", "TOKEN_REFRESHED", "REFRESH_REUSE_DETECTED");
    }

    @Test
    void logoutRevokesOnlyItsTokenFamily() throws Exception {
        JsonNode loggedIn = signIn("alice", "Test-alice-123");
        JsonNode otherSession = signIn("alice", "Test-alice-123");
        JsonNode rotated = json.readTree(refreshRequest(refresh(loggedIn)).body());

        var logout = send(post("/api/auth/logout", Map.of("refreshToken", refresh(rotated))));
        assertThat(logout.statusCode()).isEqualTo(204);
        assertInvalidRefresh(refreshRequest(refresh(rotated)));
        assertThat(refreshRequest(refresh(otherSession)).statusCode()).isEqualTo(200);
        assertThat(auditTypes("alice")).contains("LOGOUT");
    }

    @Test
    void simultaneousRefreshesHaveOneWinnerAndRevokeItsReplacement() throws Exception {
        String raw = refresh(signIn("alice", "Test-alice-123"));
        HttpRequest request = post("/api/auth/refresh", Map.of("refreshToken", raw)).build();
        var first = http.sendAsync(request, HttpResponse.BodyHandlers.ofString());
        var second = http.sendAsync(request, HttpResponse.BodyHandlers.ofString());
        List<HttpResponse<String>> outcomes = List.of(first.get(), second.get());
        assertThat(outcomes).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(200, 401);
        var winner = outcomes.stream().filter(response -> response.statusCode() == 200).findFirst().orElseThrow();
        assertInvalidRefresh(refreshRequest(refresh(json.readTree(winner.body()))));
    }

    @Test
    void locksAfterFiveFailuresAndRateLimitsTheSixthAttempt() throws Exception {
        String username = "locked.customer";
        register(username);
        Instant now = clock.instant();
        for (int attempt = 0; attempt < 5; attempt++) {
            var response = login(username, "wrong");
            assertThat(response.statusCode()).isEqualTo(401);
            assertThat(json.readTree(response.body()).get("detail").asString()).isEqualTo("Bad credentials");
        }
        var account = users.findByUsername(username).orElseThrow();
        assertThat(account.getFailedAttempts()).isEqualTo(5);
        assertThat(account.getLockedUntil()).isEqualTo(now.plus(Duration.ofMinutes(15)));

        var limited = login(username, CUSTOMER_PASSWORD);
        assertThat(limited.statusCode()).isEqualTo(429);
        assertThat(limited.headers().firstValue("Retry-After")).contains("60");
        assertThat(limited.headers().firstValue("Content-Type")).contains("application/problem+json");

        clock.advance(Duration.ofSeconds(61));
        var locked = login(username, CUSTOMER_PASSWORD);
        assertThat(locked.statusCode()).isEqualTo(401);
        assertThat(locked.body()).isEqualTo(login("unknown.customer", CUSTOMER_PASSWORD).body());
        assertThat(auditTypes(username)).contains("LOGIN_FAILED", "LOCKED");

        clock.advance(Duration.ofMinutes(15));
        signIn(username, CUSTOMER_PASSWORD);
        var recovered = users.findByUsername(username).orElseThrow();
        assertThat(recovered.getFailedAttempts()).isZero();
        assertThat(recovered.getLockedUntil()).isNull();
    }

    @Test
    void successfulLoginClearsTheConsecutiveFailureCounter() throws Exception {
        register("counter.user");
        assertThat(login("counter.user", "wrong").statusCode()).isEqualTo(401);
        assertThat(users.findByUsername("counter.user").orElseThrow().getFailedAttempts()).isEqualTo(1);
        signIn("counter.user", CUSTOMER_PASSWORD);
        assertThat(users.findByUsername("counter.user").orElseThrow().getFailedAttempts()).isZero();
    }

    @Test
    void auditRecordSurvivesRollback() {
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            audit.record(AuditType.LOGIN_FAILED, "rollback.test", "Independent audit transaction");
            status.setRollbackOnly();
        });
        assertThat(auditTypes("rollback.test")).containsExactly("LOGIN_FAILED");
    }

    @Test
    void onlyAdminsReadAuditAndRoleChangesAppearWithRequestIds() throws Exception {
        register("audit.customer");
        JsonNode customer = signIn("audit.customer", CUSTOMER_PASSWORD);
        JsonNode admin = signIn("admin", "Test-admin-123");
        String endpoint = "/api/admin/audit?username=audit.customer";
        assertThat(get(endpoint, access(customer)).statusCode()).isEqualTo(403);
        assertThat(get(endpoint, null).statusCode()).isEqualTo(401);

        var updated = send(request("/api/admin/accounts/audit.customer/roles")
                .header("Authorization", "Bearer " + access(admin))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString("{\"roles\":[\"CUSTOMER\",\"ADMIN\"]}")));
        assertThat(updated.statusCode()).isEqualTo(204);

        var response = get(endpoint, access(admin));
        assertThat(response.statusCode()).isEqualTo(200);
        List<JsonNode> entries = StreamSupport.stream(json.readTree(response.body()).spliterator(), false).toList();
        assertThat(entries).extracting(entry -> entry.get("type").asString())
                .contains("LOGIN_OK", "ACCESS_DENIED", "ROLE_CHANGED");
        assertThat(entries).allSatisfy(entry -> {
            assertThat(entry.get("username").asString()).isEqualTo("audit.customer");
            assertThat(entry.get("requestId").asString()).isNotBlank();
            assertThat(entry.get("ip").asString()).isNotBlank();
        });
        assertThat(entries).anySatisfy(entry -> {
            assertThat(entry.get("type").asString()).isEqualTo("ROLE_CHANGED");
            assertThat(entry.get("requestId").asString()).isEqualTo(updated.headers().firstValue("X-Request-Id").orElseThrow());
        });
        var refreshed = refreshRequest(refresh(customer));
        assertThat(refreshed.statusCode()).isEqualTo(200);
        assertThat(get(endpoint, access(json.readTree(refreshed.body()))).statusCode()).isEqualTo(200);
    }

    private List<String> auditTypes(String username) {
        return jdbc.queryForList("select type from security_audit where username = ?", String.class, username);
    }

    private void register(String username) throws Exception {
        var response = send(post("/api/register", Map.of("username", username, "password", CUSTOMER_PASSWORD)));
        assertThat(response.statusCode()).isEqualTo(201);
    }

    private JsonNode signIn(String username, String password) throws Exception {
        var response = login(username, password);
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Cache-Control")).contains("no-store");
        return json.readTree(response.body());
    }

    private HttpResponse<String> login(String username, String password) throws Exception {
        return send(post("/api/auth/login", Map.of("username", username, "password", password)));
    }

    private HttpResponse<String> refreshRequest(String raw) throws Exception {
        return send(post("/api/auth/refresh", Map.of("refreshToken", raw)));
    }

    private void assertInvalidRefresh(HttpResponse<String> response) {
        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.headers().firstValue("Content-Type")).contains("application/problem+json");
        assertThat(json.readTree(response.body()).get("detail").asString()).isEqualTo("Refresh token invalid");
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        var request = request(path);
        if (token != null) request.header("Authorization", "Bearer " + token);
        return send(request.GET());
    }

    private HttpRequest.Builder post(String path, Map<String, String> body) {
        return request(path).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(20));
    }

    private HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String refresh(JsonNode response) { return response.get("refreshToken").asString(); }
    private static String access(JsonNode response) { return response.get("token").asString(); }

    @TestConfiguration(proxyBeanMethods = false)
    static class ClockConfiguration {
        @Bean
        @Primary
        TestClock testClock() { return new TestClock(); }
    }

    static final class TestClock extends Clock {
        private final AtomicReference<Instant> now = new AtomicReference<>(Instant.now().truncatedTo(ChronoUnit.SECONDS));

        void advance(Duration duration) { now.updateAndGet(time -> time.plus(duration)); }

        @Override
        public Instant instant() { return now.get(); }

        @Override
        public ZoneId getZone() { return ZoneOffset.UTC; }

        @Override
        public Clock withZone(ZoneId zone) { return Clock.fixed(instant(), zone); }
    }
}
