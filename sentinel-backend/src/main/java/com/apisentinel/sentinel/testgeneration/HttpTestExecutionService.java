package com.apisentinel.sentinel.testgeneration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class HttpTestExecutionService {

    private static final Set<String> ALLOWED_METHODS = Set.of(
            "GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS"
    );

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private Environment environment;

    @Value("${sentinel.target.base-url:http://127.0.0.1:8081}")
    private String targetBaseUrl;

    @Value("${sentinel.target.allowed-hosts:127.0.0.1,localhost}")
    private String allowedTargetHosts = "127.0.0.1,localhost";

    @Value("${sentinel.target.payment-fixture-enabled:false}")
    private boolean paymentFixtureEnabled;

    @Value("${sentinel.credentials.alice:}")
    private String alicePassword;

    @Value("${sentinel.credentials.bob:}")
    private String bobPassword;

    @Value("${sentinel.credentials.admin:}")
    private String adminPassword;

    public HttpTestExecutionService() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        this.objectMapper = new ObjectMapper();
    }

    public TestExecutionResult execute(SecurityTestCase testCase) {
        if (testCase == null || testCase.testId() == null || testCase.testId().isBlank()
                || testCase.identity() == null || testCase.identity().isBlank()) {
            throw new IllegalArgumentException(
                    "Every executable test case requires a test ID and identity");
        }

        String identity = testCase.identity();
        String password = getPassword(identity);
        String targetUsername = getTargetUsername(identity);

        boolean configuredIdentity = configuredIdentityProperty(identity, "password") != null
                && !configuredIdentityProperty(identity, "password").isBlank();
        boolean builtInIdentity = Set.of("alice", "bob", "admin")
                .contains(identity.toLowerCase(Locale.ROOT));
        if (!builtInIdentity && !configuredIdentity) {
            throw new IllegalArgumentException(
                    "Unsupported benchmark identity or missing identity credentials: " + identity);
        }

        if (password == null || password.isBlank()) {
            throw new IllegalStateException(
                    "Credentials are not configured for " + identity
            );
        }

        try {
            String method = testCase.method() == null
                    ? ""
                    : testCase.method().toUpperCase(Locale.ROOT);

            if (!ALLOWED_METHODS.contains(method)) {
                throw new IllegalStateException(
                        "Unsupported HTTP method for security testing: " + method
                );
            }

            String endpoint = testCase.endpoint();

            if (endpoint == null || !endpoint.startsWith("/")
                    || endpoint.startsWith("//")
                    || endpoint.contains("?")
                    || endpoint.contains("#")
                    || endpoint.contains("\\")) {
                throw new IllegalStateException(
                        "Endpoint must be an absolute path starting with /"
                );
            }

            if (shouldResolveLocalPaymentFixture(testCase, method, endpoint)) {

                String fixtureIdentity =
                        identity.equalsIgnoreCase("admin")
                                ? "alice"
                                : identity;

                String fixturePassword = getPassword(fixtureIdentity);
                String fixtureUsername =
                        getTargetUsername(fixtureIdentity);

                UUID paymentId = createPaymentAndResolveId(
                        fixtureIdentity,
                        fixtureUsername,
                        fixturePassword
                );

                endpoint = "/api/payments/" + paymentId + "/approve";
            }

            HttpResponse<String> response = sendRequest(
                    targetUsername,
                    method,
                    endpoint,
                    password,
                    testCase.requestBody()
            );

            boolean passed =
                    response.statusCode() == testCase.expectedStatus();

            return new TestExecutionResult(
                    testCase.testId(),
                    identity,
                    endpoint,
                    testCase.expectedStatus(),
                    response.statusCode(),
                    passed,
                    response.body(),
                    Instant.now()
            );

        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();

            throw new IllegalStateException(
                    "HTTP test execution was interrupted", exception
            );

        } catch (IllegalArgumentException exception) {
            // Preserve request-validation failures so the REST exception
            // handler can return a client error rather than a generic 500.
            throw exception;

        } catch (IllegalStateException exception) {
            // Preserve explicit target-policy and benchmark-fixture failures.
            throw exception;

        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Failed to execute test " + testCase.testId(),
                    exception
            );
        }
    }

    @Autowired
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    private String getPassword(String identity) {
        String configured = configuredIdentityProperty(identity, "password");
        if (configured != null) {
            return configured;
        }
        return switch (identity.toLowerCase(Locale.ROOT)) {
            case "alice" -> alicePassword;
            case "bob" -> bobPassword;
            case "admin" -> adminPassword;
            default -> "";
        };
    }

    private String getTargetUsername(String identity) {
        String configured = configuredIdentityProperty(identity, "username");
        if (configured != null && !configured.isBlank()) {
            return configured;
        }
        if (!Set.of("alice", "bob", "admin").contains(identity.toLowerCase(Locale.ROOT))) {
            return identity;
        }
        return switch (identity.toLowerCase(Locale.ROOT)) {
            case "alice" -> "sentinel_alice";
            case "bob" -> "sentinel_bob";
            case "admin" -> "sentinel_admin";
            default -> throw new IllegalArgumentException(
                    "Unsupported benchmark identity: " + identity
            );
        };
    }

    private String configuredIdentityProperty(String identity, String field) {
        if (environment == null || identity == null
                || !identity.matches("[A-Za-z0-9_.-]{1,100}")) {
            return null;
        }
        return environment.getProperty(
                "sentinel.credentials.identities." + identity + "." + field
        );
    }

    private UUID createPaymentAndResolveId(
            String identity,
            String targetUsername,
            String password
    ) throws Exception {

        int accountId = switch (identity.toLowerCase()) {
            case "alice" -> 203;
            case "bob" -> 204;
            default -> throw new IllegalArgumentException(
                    "Payment fixture identity must be Alice or Bob"
            );
        };

        String body = """
                {
                    "amount": 250.00,
                    "currency": "INR",
                    "beneficiaryReference": "API-SENTINEL-BFLA-%s",
                    "sourceAccountId": %d
                }
                """.formatted(identity.toUpperCase(), accountId);

        HttpResponse<String> response = sendRequest(
                targetUsername,
                "POST",
                "/api/payments",
                password,
                body
        );

        if (response.statusCode() != 201) {
            throw new IllegalStateException(
                    "Could not create BFLA payment fixture. HTTP "
                            + response.statusCode()
                            + ". Response: " + response.body()
            );
        }

        JsonNode json = objectMapper.readTree(response.body());
        String paymentId = json.path("id").asText();

        try {
            return UUID.fromString(paymentId);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(
                    "Payment creation response contained an invalid UUID: "
                            + paymentId,
                    exception
            );
        }
    }

    private boolean shouldResolveLocalPaymentFixture(
            SecurityTestCase testCase, String method, String endpoint) {
        if (!paymentFixtureEnabled
                || !"POST".equals(method)
                || !"payments".equalsIgnoreCase(testCase.targetResource())
                || !endpoint.matches("/api/payments/[^/]+/approve")) {
            return false;
        }
        try {
            return isLoopbackHost(URI.create(targetBaseUrl).getHost());
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private boolean isLoopbackHost(String host) {
        String normalized = host == null ? "" : host
                .replace("[", "").replace("]", "")
                .toLowerCase(Locale.ROOT);
        return normalized.equals("localhost")
                || normalized.equals("::1")
                || normalized.startsWith("127.");
    }

    private HttpResponse<String> sendRequest(
            String username,
            String method,
            String endpoint,
            String password,
            String requestBody
    ) throws Exception {

        String credentials = username + ":" + password;

        String authorization = "Basic " +
                Base64.getEncoder().encodeToString(
                        credentials.getBytes(StandardCharsets.UTF_8)
                );

        URI baseUri = URI.create(targetBaseUrl);

        if (baseUri.getHost() == null
                || !("http".equalsIgnoreCase(baseUri.getScheme())
                        || "https".equalsIgnoreCase(baseUri.getScheme()))
                || baseUri.getUserInfo() != null
                || baseUri.getQuery() != null
                || baseUri.getFragment() != null) {
            throw new IllegalStateException(
                    "Target base URL must be an HTTP(S) URL without user info, query, or fragment"
            );
        }

        String configuredHost = baseUri.getHost().toLowerCase(Locale.ROOT);
        boolean hostAllowed = java.util.Arrays.stream(
                        allowedTargetHosts == null ? new String[0] : allowedTargetHosts.split(","))
                .map(String::trim)
                .filter(host -> !host.isEmpty())
                .anyMatch(host -> host.equalsIgnoreCase(configuredHost));
        if (!hostAllowed) {
            throw new IllegalStateException(
                    "Target policy rejected the configured host",
                    new IllegalArgumentException(
                            "Configured target host is not allowlisted. Add it to sentinel.target.allowed-hosts only for an authorized target."
                    )
            );
        }
        if ("http".equalsIgnoreCase(baseUri.getScheme())
                && !isLoopbackHost(configuredHost)) {
            throw new IllegalStateException(
                    "Remote targets must use HTTPS because scanner credentials are sent with each request."
            );
        }

        URI uri = baseUri.resolve(endpoint);

        if (!baseUri.getScheme().equalsIgnoreCase(uri.getScheme())
                || !baseUri.getHost().equalsIgnoreCase(uri.getHost())
                || baseUri.getPort() != uri.getPort()) {
            throw new IllegalArgumentException(
                    "Test endpoint must remain on the configured target host"
            );
        }

        HttpRequest.BodyPublisher bodyPublisher =
                requestBody == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(
                                requestBody, StandardCharsets.UTF_8
                        );

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(uri)
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", authorization)
                .header("Accept", "application/json");

        if (requestBody != null) {
            builder.header("Content-Type", "application/json");
        }

        HttpRequest request = builder
                .method(method, bodyPublisher)
                .build();

        return httpClient.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
    }
}
