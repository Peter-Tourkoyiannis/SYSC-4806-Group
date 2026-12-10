package com.SYSC4806.MiniShopifyApp;

import com.SYSC4806.MiniShopifyApp.model.User;
import com.SYSC4806.MiniShopifyApp.repository.UserRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
@ActiveProfiles("test")
@Import(ErrorPageIntegrationTest.ErrorTestConfiguration.class)
public class ErrorPageIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private HttpClient client;
    private User user;

    private static final String PASSWORD = "password123";

    @BeforeEach
    void setUp() throws Exception {

        String username = "error-test-" + UUID.randomUUID();

        user = userRepository.saveAndFlush(
                new User("Test User", username,
                        passwordEncoder.encode(PASSWORD),
                        User.Role.CUSTOMER));

        CookieManager cookieManager = new CookieManager();
        cookieManager.setCookiePolicy(CookiePolicy.ACCEPT_ALL);

        client = HttpClient.newBuilder()
                .cookieHandler(cookieManager)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();

        // Retrieve the login page and its CSRF token.
        HttpResponse<String> loginPage = get("/login");

        assertEquals(200, loginPage.statusCode());

        Pattern pattern = Pattern.compile(
                "<input\\b(?=[^>]*\\bname=\"_csrf\")"
                        + "(?=[^>]*\\bvalue=\"([^\"]+)\")[^>]*>"
        );

        Matcher matcher = pattern.matcher(loginPage.body());

        assertTrue(matcher.find(), "CSRF token not found");

        String csrfToken = matcher.group(1);

        String form = "username=" + encode(username)
                + "&password=" + encode(PASSWORD)
                + "&_csrf=" + encode(csrfToken);

        HttpRequest loginRequest = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl() + "/login"))
                .header("Content-Type",
                        "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();

        HttpResponse<String> loginResponse = client.send(
                loginRequest,
                HttpResponse.BodyHandlers.ofString());

        assertEquals(302, loginResponse.statusCode());

        // Confirm that authentication succeeded.
        assertEquals(200, get("/cart").statusCode());
    }

    @AfterEach
    void cleanUp() {

        if (user != null) {
            userRepository.deleteById(user.getId());
        }
    }

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private HttpResponse<String> get(String path) throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl() + path))
                .header("Accept", "text/html")
                .GET()
                .build();

        return client.send(
                request,
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void testCustom404Page() throws Exception {

        HttpResponse<String> response = get("/nonexistent-page");

        assertEquals(404, response.statusCode());

        assertTrue(response.body().contains("Page Not Found"));
        assertTrue(response.body().contains("Back to Home"));
    }

    @Test
    void testCustom500Page() throws Exception {

        HttpResponse<String> response = get("/test/internal-error");

        assertEquals(500, response.statusCode());

        assertTrue(response.body().contains("Internal Server Error"));
        assertTrue(response.body().contains("Back to Home"));
    }

    @TestConfiguration
    static class ErrorTestConfiguration {

        @Bean
        TestErrorController testErrorController() {
            return new TestErrorController();
        }
    }

    @TestComponent
    @RestController
    static class TestErrorController {

        @GetMapping("/test/internal-error")
        public String triggerError() {

            throw new RuntimeException(
                    "Intentional exception for error page testing");
        }
    }
}