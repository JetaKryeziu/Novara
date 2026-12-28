package com.novara.security;

import com.novara.service.StudentResources;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:n10;MODE=MySQL",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.sql.init.schema-locations=classpath:db/migration/V1__private_lecture_materials.sql,"
                + "classpath:db/migration/V2__learning_history_and_playtime.sql,"
                + "classpath:db/migration/V3__seed_roles.sql"
})
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@ActiveProfiles("test")
@Import({AuthorizationTest.Probe.class, AuthorizationTest.ProbeService.class})
class AuthorizationTest {
    private static final String SECRET = UUID.randomUUID().toString();
    private static final List<String> RESOURCES = List.of("course", "lecture", "material", "star",
            "question", "option", "attempt", "transaction", "session");

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate sql;
    @Autowired StudentResources resources;

    @BeforeAll
    static void fixture(@Autowired JdbcTemplate db, @Autowired PasswordEncoder encoder) {
        String hash = encoder.encode(SECRET);
        for (int id = 1; id <= 3; id++) {
            db.update("""
                    insert into users select ?, id, ?, ?, 'Test', true, current_timestamp
                    from roles where name=?
                    """, id, id + "@example.test", hash, id == 3 ? "ADMIN" : "STUDENT");
        }
        db.update("insert into courses values (1,1,'Private course',null)");
        db.update("insert into lectures values (1,1,'Private lecture',null)");
        db.update("insert into lecture_materials values (1,1,'a.pdf','private-key',1,'application/pdf','READY',now(),null)");
        db.update("insert into stars values (1,1,null,'Concept','AVAILABLE',null,null)");
        db.update("insert into questions values (1,1,'BASE',1,'Prompt','Explanation',1,1)");
        db.update("insert into answer_options values (1,1,'Answer',1,true)");
        db.update("insert into question_attempts values (1,1,1,1,'try',true,now())");
        db.update("insert into game_sessions values (1,1,'game','OPEN',5,now(),now(),null)");
        db.update("insert into playtime_transactions values (1,1,1,1,null,'REWARD',10,'reward',now())");
        db.update("insert into playtime_transactions values (2,1,null,null,1,'DEBIT',-5,'use',now())");
    }

    private MockHttpSession login(int id) throws Exception {
        var result = mvc.perform(post("/login").with(csrf())
                        .param("username", id + "@example.test").param("password", SECRET))
                .andExpect(authenticated()).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    @Test
    void anonymousRequestsRequireLogin() throws Exception {
        for (String path : List.of("/admin/probe", "/student/material/1", "/unclassified")) {
            mvc.perform(get(path)).andExpect(redirectedUrl("/login"));
        }
    }

    @Test
    void rolesAreDisjointAndUnclassifiedRoutesStayClosed() throws Exception {
        var student = login(1);
        var admin = login(3);
        mvc.perform(get("/admin/probe").session(admin)).andExpect(status().isOk());
        mvc.perform(get("/admin/probe?role=ADMIN").session(student)).andExpect(status().isForbidden());
        mvc.perform(get("/student/material/1").session(admin)).andExpect(status().isForbidden());
        for (var session : List.of(student, admin)) {
            mvc.perform(get("/unclassified").session(session)).andExpect(status().isForbidden());
        }
    }

    @Test
    void ownerOnlyEvenWithForgedParametersAndDirectUrls() throws Exception {
        var owner = login(1);
        var other = login(2);
        for (String resource : RESOURCES) {
            String path = "/student/" + resource + "/";
            mvc.perform(get(path + "1").session(owner)).andExpect(status().isOk());
            mvc.perform(get(path + "1").session(other).param("ownerId", "1")
                            .param("studentId", "1").param("role", "ADMIN"))
                    .andExpect(status().isNotFound()).andExpect(content().string(""));
            mvc.perform(get(path + "999").session(other))
                    .andExpect(status().isNotFound()).andExpect(content().string(""));
        }
        mvc.perform(get("/student/transaction/2").session(owner)).andExpect(status().isOk());
        mvc.perform(get("/student/transaction/2").session(other)).andExpect(status().isNotFound());
    }

    @Test
    void archivedAncestorClosesEducationalAccessWithoutDeletingHistory() throws Exception {
        var owner = login(1);
        sql.update("update courses set archived_at=now() where id=1");
        try {
            for (String resource : RESOURCES) {
                if (!resource.equals("session")) {
                    mvc.perform(get("/student/" + resource + "/1").session(owner)).andExpect(status().isNotFound());
                }
            }
            assertEquals(2, sql.queryForObject("select count(*) from playtime_transactions", Integer.class));
        } finally {
            sql.update("update courses set archived_at=null where id=1");
        }
    }

    @Test
    void disabledAndReassignedSessionsLoseAccess() throws Exception {
        var student = login(1);
        var admin = login(3);
        sql.update("update users set enabled=false where id=1");
        sql.update("update users set role_id=(select id from roles where name='STUDENT') where id=3");
        try {
            mvc.perform(get("/student/course/1").session(student))
                    .andExpect(status().isForbidden()).andExpect(content().string(""));
            mvc.perform(get("/admin/probe").session(admin)).andExpect(status().isForbidden());
            mvc.perform(get("/student/course/1").session(admin)).andExpect(status().isForbidden());
        } finally {
            sql.update("update users set enabled=true where id=1");
            sql.update("update users set role_id=(select id from roles where name='ADMIN') where id=3");
        }
    }

    @Test
    void csrfAndAdminRoleAreBothRequired() throws Exception {
        var admin = login(3);
        mvc.perform(post("/admin/probe").session(admin)).andExpect(status().isForbidden());
        mvc.perform(post("/admin/probe").session(login(1)).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(post("/admin/probe").session(admin).with(csrf())).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @Transactional
    void directServiceCallCannotUseAdminPrivilege() {
        assertThrows(AccessDeniedException.class, () -> resources.material(1));
    }

    @org.springframework.boot.test.context.TestComponent
    @RestController
    static class Probe {
        private final ProbeService service;

        Probe(ProbeService service) {
            this.service = service;
        }

        @RequestMapping(value = {"/admin/probe", "/unclassified"}, method = {RequestMethod.GET, RequestMethod.POST})
        public String probe() {
            return "ok";
        }

        @GetMapping("/student/{kind}/{id}")
        public String check(@PathVariable String kind, @PathVariable long id) {
            service.read(kind, id);
            return "ok";
        }
    }

    static class ProbeService {
        private final StudentResources resources;

        ProbeService(StudentResources resources) {
            this.resources = resources;
        }

        @Transactional(readOnly = true)
        public void read(String kind, long id) {
            switch (kind) {
                case "course" -> resources.course(id);
                case "lecture" -> resources.lecture(id);
                case "material" -> resources.material(id);
                case "star" -> resources.star(id);
                case "question" -> resources.question(id);
                case "option" -> resources.option(id);
                case "attempt" -> resources.attempt(id);
                case "transaction" -> resources.transaction(id);
                case "session" -> resources.session(id);
                default -> throw new IllegalArgumentException();
            }
        }
    }
}
