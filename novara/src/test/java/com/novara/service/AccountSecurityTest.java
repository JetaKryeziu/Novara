package com.novara.service;

import com.novara.dto.RegistrationRequest;
import com.novara.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.web.WebAttributes;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static com.novara.service.RegistrationService.Result.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:n09;MODE=MySQL",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.sql.init.schema-locations=classpath:db/migration/V1__private_lecture_materials.sql,"
                + "classpath:db/migration/V2__learning_history_and_playtime.sql,"
                + "classpath:db/migration/V3__seed_roles.sql",
        "logging.level.org.hibernate.orm.jdbc.error=OFF"
})
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@ActiveProfiles("test")
class AccountSecurityTest {
    private final RegistrationService registration;
    private final UserRepository users;
    private final BCryptPasswordEncoder encoder;
    private final MockMvc mvc;
    private final JdbcTemplate sql;
    private final JsonMapper json;
    private final String password = UUID.randomUUID().toString();

    @Autowired
    AccountSecurityTest(RegistrationService registration, UserRepository users,
                        BCryptPasswordEncoder encoder, MockMvc mvc, JdbcTemplate sql, JsonMapper json) {
        this.registration = registration;
        this.users = users;
        this.encoder = encoder;
        this.mvc = mvc;
        this.sql = sql;
        this.json = json;
    }

    private RegistrationRequest request(String email) {
        return new RegistrationRequest(email, " Student ", password);
    }

    @Test
    void studentRegistrationNormalizesAndHashes() {
        var input = request("  Learner@Example.test ");
        assertEquals(CREATED, registration.register(input));
        var account = users.findByEmail("learner@example.test").orElseThrow();
        assertEquals("Student", account.getDisplayName());
        assertTrue(account.isEnabled());
        assertTrue(encoder.matches(password, account.passwordHashForAuthentication()));
        assertFalse(account.passwordHashForAuthentication().equals(password));
        assertFalse(input.toString().contains(password));
        assertFalse(json.writeValueAsString(input).contains(password));
    }

    @Test
    void registrationCannotSetPrivileges() throws Exception {
        var input = json.readValue("""
                {"email":"public@example.test","password":"%s","displayName":"Public",
                 "role":"ADMIN","id":999,"enabled":false}
                """.formatted(password), RegistrationRequest.class);
        assertEquals(CREATED, registration.register(input));
        assertNotEquals(999L, users.findByEmail(input.email()).orElseThrow().getId());
        mvc.perform(post("/login").with(csrf()).param("username", input.email()).param("password", password))
                .andExpect(authenticated().withRoles("STUDENT"));
    }

    @Test
    void registrationValidatesFieldsAndUtf8Bytes() {
        String email = "limits@example.test";
        for (var invalid : List.of(request("invalid"), request(" "),
                new RegistrationRequest(email, " ", password),
                new RegistrationRequest(email, "x".repeat(121), password),
                new RegistrationRequest(email, "A", null),
                new RegistrationRequest(email, "A", "a".repeat(14)),
                new RegistrationRequest(email, "A", "é".repeat(37)))) {
            assertEquals(INVALID_INPUT, registration.register(invalid));
        }
        assertEquals(CREATED, registration.register(new RegistrationRequest(email, "A", "é".repeat(36))));
    }

    @Test
    void duplicateCannotReplaceExistingAccount() {
        assertEquals(CREATED, registration.register(request("duplicate@example.test")));
        var replacement = new RegistrationRequest(" DUPLICATE@example.test ", "Other", UUID.randomUUID().toString());
        assertEquals(UNAVAILABLE, registration.register(replacement));
        assertTrue(encoder.matches(password, users.findByEmail(replacement.email()).orElseThrow()
                .passwordHashForAuthentication()));
    }

    @Test
    void simultaneousRegistrationsCreateExactlyOneStudent() throws Exception {
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var results = List.of("race@example.test", " RACE@example.test ").stream()
                    .map(email -> pool.submit(() -> {
                        start.await();
                        return registration.register(request(email));
                    })).toList();
            start.countDown();
            var outcomes = List.of(results.getFirst().get(30, TimeUnit.SECONDS),
                    results.getLast().get(30, TimeUnit.SECONDS));
            assertTrue(outcomes.containsAll(List.of(CREATED, UNAVAILABLE)));
        }
        assertEquals(1, sql.queryForObject("select count(*) from users where email='race@example.test'", Integer.class));
    }

    @Test
    void loginRotatesSessionAndLogoutRequiresCsrfAndInvalidates() throws Exception {
        assertEquals(CREATED, registration.register(request("session@example.test")));
        var session = new MockHttpSession();
        String prior = session.getId();
        mvc.perform(post("/login").session(session).with(req -> {
                    req.setRequestedSessionId(prior);
                    req.setRequestedSessionIdValid(true);
                    req.setRequestedSessionIdFromCookie(true);
                    return req;
                }).with(csrf())
                        .param("username", " SESSION@example.test ").param("password", password))
                .andExpect(authenticated().withUsername("session@example.test").withRoles("STUDENT"));
        assertFalse(prior.equals(session.getId()));
        mvc.perform(post("/logout").session(session)).andExpect(status().isForbidden());
        assertFalse(session.isInvalid());
        mvc.perform(post("/logout").session(session).with(csrf()))
                .andExpect(redirectedUrl("/login?logout")).andExpect(unauthenticated())
                .andExpect(cookie().maxAge("JSESSIONID", 0));
        assertTrue(session.isInvalid());
    }

    @Test
    void publicHomeAndPrivateRouteProtection() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk());
        mvc.perform(get("/private")).andExpect(redirectedUrl("/login"));
        mvc.perform(post("/login")).andExpect(status().isForbidden());
        mvc.perform(post("/register")).andExpect(status().isForbidden());
    }

    @Test
    void generatedLoginRendersForEveryRedirectTarget() throws Exception {
        for (String url : List.of("/login", "/login?error", "/login?logout")) {
            String html = mvc.perform(get(url)).andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertTrue(html.contains("name=\"password\""), url);
        }
    }

    @Test
    void generatedErrorPageNeverRendersExceptionDetails() throws Exception {
        String html = mvc.perform(get("/login?error").sessionAttr(WebAttributes.AUTHENTICATION_EXCEPTION,
                        new BadCredentialsException("private diagnostic detail")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertTrue(html.contains("Invalid credentials"));
        assertFalse(html.contains("private diagnostic detail"));
        assertFalse(html.contains("BadCredentialsException"));
    }

    @Test
    void invalidUnknownAndDisabledLoginsHaveIdenticalFailures() throws Exception {
        String email = "invalid@example.test";
        assertEquals(CREATED, registration.register(request(email)));
        reject(email, UUID.randomUUID().toString());
        reject(email, "é".repeat(37));
        reject("missing@example.test", password);
        sql.update("update users set enabled=false where email=?", email);
        reject(email, password);
    }

    private void reject(String email, String secret) throws Exception {
        var session = new MockHttpSession();
        mvc.perform(post("/login").session(session).with(csrf()).param("username", email).param("password", secret))
                .andExpect(unauthenticated()).andExpect(redirectedUrl("/login?error"));
        String html = mvc.perform(get("/login?error").session(session))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertTrue(html.contains("Invalid credentials"));
        assertFalse(html.contains(email));
        assertFalse(html.contains(secret));
        assertFalse(html.contains("Exception"));
        assertFalse(html.contains("disabled"));
    }

    @Test
    void adminOnlyCreatedOnExplicitOptInAndNeverOverwrites() throws Exception {
        var runner = new AdministratorProvisioning(registration);
        String email = "admin@example.test";
        var env = new java.util.HashMap<>(Map.of("NOVARA_ADMIN_EMAIL", email,
                "NOVARA_ADMIN_PASSWORD", password, "NOVARA_ADMIN_DISPLAY_NAME", "Administrator"));
        runner.provision(env);
        assertTrue(users.findByEmail(email).isEmpty());
        assertThrows(IllegalStateException.class, () -> runner.provision(Map.of("NOVARA_PROVISION_ADMIN", "true")));
        env.put("NOVARA_PROVISION_ADMIN", "true");
        runner.provision(env);
        assertThrows(IllegalStateException.class, () -> runner.provision(env));
        mvc.perform(post("/login").with(csrf()).param("username", email).param("password", password))
                .andExpect(authenticated().withRoles("ADMIN"));
        assertEquals(CREATED, registration.register(request("existing@example.test")));
        env.put("NOVARA_ADMIN_EMAIL", "Existing@example.test");
        assertThrows(IllegalStateException.class, () -> runner.provision(env));
        mvc.perform(post("/login").with(csrf()).param("username", "existing@example.test").param("password", password))
                .andExpect(authenticated().withRoles("STUDENT"));
    }
}
