package com.novara.service.material;

import com.novara.security.DatabaseUserDetailsService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:n21;MODE=MySQL",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.sql.init.schema-locations=classpath:db/migration/V1__private_lecture_materials.sql,"
                + "classpath:db/migration/V2__learning_history_and_playtime.sql,"
                + "classpath:db/migration/V3__seed_roles.sql"
})
@ActiveProfiles("test")
class MaterialRetrievalTest {
    @TempDir static Path root;
    private static final byte[] SAMPLE = {1, 2, 3, 4};

    @Autowired MaterialRetrieval retrieval;
    @Autowired DatabaseUserDetailsService details;
    @Autowired JdbcTemplate db;

    @DynamicPropertySource
    static void storageProperties(DynamicPropertyRegistry properties) {
        properties.add("novara.storage.root", () -> root.toString());
        properties.add("novara.storage.max-bytes", () -> 64);
    }

    @BeforeAll
    static void fixture(@Autowired JdbcTemplate sql, @Autowired MaterialStorage storage) throws IOException {
        for (int id = 1; id <= 4; id++) {
            sql.update("""
                    insert into users select ?, id, ?, 'unused', 'Test', ?, now()
                    from roles where name=?
                    """, id, id + "@example.test", id != 4, id == 3 ? "ADMIN" : "STUDENT");
        }
        sql.update("insert into courses values (1,1,'Course',null)");
        sql.update("insert into lectures values (1,1,'Lecture',null)");
        try (var pending = storage.store(new ByteArrayInputStream(SAMPLE))) {
            assertTrue(java.nio.file.Files.isRegularFile(root.resolve(pending.storageKey())));
            sql.update("insert into lecture_materials values (1,1,'a.pdf',?,4,'application/pdf','READY',now(),null)",
                    pending.storageKey());
            pending.retainAfterCommit();
        }
        sql.update("insert into lecture_materials values (2,1,'b.pdf',?,4,'application/pdf','READY',now(),null)",
                UUID.randomUUID().toString());
        sql.update("insert into lecture_materials values (3,1,'c.pdf','../invalid',4,'application/pdf','READY',now(),null)");
    }

    private void asAccount(int id) {
        var principal = details.loadUserByUsername(id + "@example.test");
        var token = UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
        token.eraseCredentials();
        SecurityContextHolder.getContext().setAuthentication(token);
    }

    @AfterEach
    void clearIdentity() {
        SecurityContextHolder.clearContext();
    }

    private void unavailable(long id) {
        var error = assertThrows(ResponseStatusException.class, () -> retrieval.open(id));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        assertNull(error.getReason());
        assertNull(error.getCause());
    }

    @Test
    void ownerStreamsWithoutExposingPath() throws IOException {
        asAccount(1);
        try (var content = retrieval.open(1)) {
            var destination = new ByteArrayOutputStream();
            content.writeTo(destination);
            assertEquals(SAMPLE.length, content.sizeBytes());
            assertArrayEquals(SAMPLE, destination.toByteArray());
        }
    }

    @Test
    void deniesAnonymousOtherStudentAdminAndDisabledAccount() {
        assertThrows(AuthenticationCredentialsNotFoundException.class, () -> retrieval.open(1));
        asAccount(2);
        unavailable(1);
        asAccount(3);
        assertThrows(AccessDeniedException.class, () -> retrieval.open(1));
        asAccount(4);
        assertThrows(AccessDeniedException.class, () -> retrieval.open(1));
    }

    @Test
    void disabledOwnerLosesAccessInExistingSession() {
        asAccount(1);
        db.update("update users set enabled=false where id=1");
        try {
            assertThrows(AccessDeniedException.class, () -> retrieval.open(1));
        } finally {
            db.update("update users set enabled=true where id=1");
        }
    }

    @Test
    void archivedMaterialOrAncestorIsUnavailable() {
        asAccount(1);
        for (String table : new String[]{"lecture_materials", "lectures", "courses"}) {
            db.update("update " + table + " set archived_at=now() where id=1");
            try {
                unavailable(1);
            } finally {
                db.update("update " + table + " set archived_at=null where id=1");
            }
        }
    }

    @Test
    void missingFileInvalidDatabaseKeyAndUnknownIdHaveSameFailure() {
        asAccount(1);
        unavailable(2);
        unavailable(3);
        unavailable(999);
    }
}
