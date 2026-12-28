package com.novara.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import tools.jackson.databind.json.JsonMapper;

import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.address=127.0.0.1",
        "server.servlet.session.cookie.secure=false",
        "spring.datasource.url=jdbc:h2:mem:n10dispatch;MODE=MySQL",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.sql.init.schema-locations=classpath:db/migration/V1__private_lecture_materials.sql,"
                + "classpath:db/migration/V2__learning_history_and_playtime.sql,"
                + "classpath:db/migration/V3__seed_roles.sql"
})
@ActiveProfiles("test")
@Import({AuthorizationTest.Probe.class, AuthorizationTest.ProbeService.class, ErrorDispatchTest.Diagnostics.class})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ErrorDispatchTest {
    @Value("${local.server.port}") int port;
    @Autowired JsonMapper json;
    private final HttpClient student = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();

    private URI url(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }

    private HttpResponse<String> get(HttpClient client, String path, String accept) throws Exception {
        return client.send(HttpRequest.newBuilder(url(path)).header("Accept", accept).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @BeforeAll
    void signIn(@Autowired JdbcTemplate db, @Autowired PasswordEncoder encoder) throws Exception {
        String password = UUID.randomUUID().toString();
        db.update("""
                insert into users select 1, id, 'student@example.test', ?, 'Test', true, current_timestamp
                from roles where name='STUDENT'
                """, encoder.encode(password));
        var page = get(student, "/login", "text/html");
        var token = Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"").matcher(page.body());
        assertTrue(token.find(), "Expected a CSRF token in the generated login page");
        String form = "username=student%40example.test&password=" + password
                + "&_csrf=" + URLEncoder.encode(token.group(1), StandardCharsets.UTF_8);
        var login = student.send(HttpRequest.newBuilder(url("/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form)).build(), HttpResponse.BodyHandlers.discarding());
        assertEquals(302, login.statusCode());
        assertEquals("/", URI.create(login.headers().firstValue("Location").orElseThrow()).getPath());
    }

    @Test
    void missingResourceKeepsIts404ThroughServletErrorDispatch() throws Exception {
        var result = get(student, "/student/material/999", "application/json");
        assertEquals(404, result.statusCode());
        assertEquals("ERROR", result.headers().firstValue("X-Test-Dispatcher").orElseThrow());
        assertEquals(404, json.readTree(result.body()).path("status").asInt());
    }

    @Test
    void directRequestsStayProtected() throws Exception {
        for (String path : List.of("/error", "/admin/probe", "/unclassified")) {
            var denied = get(student, path, "text/html");
            assertEquals(403, denied.statusCode());
            assertTrue(denied.headers().firstValue("X-Test-Dispatcher").isEmpty());
        }
        try (var anonymous = HttpClient.newHttpClient()) {
            assertEquals(302, get(anonymous, "/error", "text/html").statusCode());
            assertEquals(404, get(anonymous, "/css/missing.css", "text/html").statusCode());
        }
    }

    @Test
    void diagnosticsStayPrivateEvenWithDebugParameters() throws Exception {
        for (String type : List.of("application/json", "text/html")) {
            var result = get(student, "/student/failure?trace=true&message=true&errors=true", type);
            assertEquals(500, result.statusCode());
            assertEquals("ERROR", result.headers().firstValue("X-Test-Dispatcher").orElseThrow());
            for (String detail : List.of("private-marker", "SELECT", "SQLException", "IllegalStateException",
                    "com.novara", "java.lang", "org.springframework")) {
                assertFalse(result.body().contains(detail), "Internal detail in " + type);
            }
            if (type.equals("application/json")) {
                var body = json.readTree(result.body());
                assertEquals(500, body.path("status").asInt());
                for (String field : List.of("exception", "trace", "message", "errors")) {
                    assertFalse(body.has(field), field);
                }
            }
        }
    }

    @TestComponent
    @RestController
    static class Diagnostics implements WebMvcConfigurer {
        @GetMapping("/student/failure")
        public void fail() {
            throw new IllegalStateException("private-marker", new java.sql.SQLException("SELECT private-marker"));
        }

        @Override
        public void addInterceptors(InterceptorRegistry registry) {
            registry.addInterceptor(new HandlerInterceptor() {
                @Override
                public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                    response.setHeader("X-Test-Dispatcher", request.getDispatcherType().name());
                    return true;
                }
            }).addPathPatterns("/error");
        }
    }
}
