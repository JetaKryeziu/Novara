package com.novara.repository;

import com.novara.entity.*;
import com.novara.service.QuestionResponseMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:n07;MODE=MySQL",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.sql.init.schema-locations=classpath:db/migration/V1__private_lecture_materials.sql,"
                + "classpath:db/migration/V2__learning_history_and_playtime.sql"
})
@ActiveProfiles("test")
@Transactional
class LearningRepositoryTest {
    private static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

    @Autowired JdbcTemplate sql;
    @Autowired RoleRepository roles;
    @Autowired UserRepository users;
    @Autowired CourseRepository courses;
    @Autowired LectureRepository lectures;
    @Autowired LectureMaterialRepository materials;
    @Autowired EntityManager em;
    @Autowired StarRepository stars;
    @Autowired QuestionRepository questions;
    @Autowired AnswerOptionRepository options;
    @Autowired QuestionAttemptRepository attempts;
    @Autowired PlaytimeTransactionRepository ledger;
    @Autowired GameSessionRepository sessions;
    @Autowired QuestionResponseMapper responseMapper;
    @Autowired JsonMapper json;

    private User student;
    private LectureMaterial material;
    private Star star;
    private Question base;
    private AnswerOption answer;

    @BeforeEach
    void seed() {
        sql.update("insert into roles values (1, 'STUDENT')");
        sql.update("insert into users values (1, 1, 'a@example.test', 'unused', 'A', true, current_timestamp)");
        sql.update("insert into users values (2, 1, 'b@example.test', 'unused', 'B', true, current_timestamp)");
        sql.update("insert into courses values (1, 1, 'Physics', null)");
        sql.update("insert into lectures values (1, 1, 'Light', null)");
        sql.update("insert into lecture_materials values (1, 1, 'x.pdf', 'x', 1, 'application/pdf', 'READY', current_timestamp, null)");
        student = em.find(User.class, 1L);
        material = em.find(LectureMaterial.class, 1L);
        star = stars.save(new Star(material, "Reflection"));
        base = question(QuestionKind.BASE);
        answer = options.save(new AnswerOption(base, "A", 1, true));
    }

    private Question question(QuestionKind kind) {
        return questions.save(new Question(star, kind, 1, "Prompt", "Explanation", 3, 1));
    }

    @Test
    void studentJsonContainsOnlyDisplayFieldsInPositionOrder() {
        var other = options.save(new AnswerOption(base, "B", 2, false));
        var response = responseMapper.toResponse(base, List.of(other, answer));
        var expected = json.readTree("""
                {"id":%d,"prompt":"Prompt","options":[{"id":%d,"text":"A"},{"id":%d,"text":"B"}]}
                """.formatted(base.getId(), answer.getId(), other.getId()));
        assertEquals(expected, json.readTree(json.writeValueAsString(response)));
    }

    @Test
    void projectionRejectsForeignAndUnpersistedOptions() {
        var foreign = options.save(new AnswerOption(question(QuestionKind.VARIANT), "B", 1, true));
        assertThrows(IllegalArgumentException.class, () -> responseMapper.toResponse(base, List.of(answer, foreign)));
        var pending = new AnswerOption(base, "B", 2, false);
        assertThrows(IllegalArgumentException.class, () -> responseMapper.toResponse(base, List.of(answer, pending)));
    }

    @Test
    void persistAndReloadEntireHierarchy() {
        Role role = roles.save(new Role(Role.Name.ADMIN));
        User owner = users.save(new User(role, "owner@example.test", "unused", "Owner", true, NOW));
        Course course = courses.save(new Course(owner, "Astronomy"));
        Lecture lecture = lectures.save(new Lecture(course, "Orbits"));
        LectureMaterial pdf = materials.save(new LectureMaterial(lecture, "orbits.pdf", "orbits",
                150, "application/pdf", "READY", NOW));
        Star concept = stars.save(new Star(pdf, "Gravity"));
        Question question = questions.save(new Question(concept, QuestionKind.BASE, 1, "Q", "E", 1, 1));
        AnswerOption option = options.save(new AnswerOption(question, "A", 1, true));
        em.flush();
        em.clear();

        User loaded = options.findOwnedById(option.getId(), owner.getId()).orElseThrow()
                .getQuestion().getStar().getMaterial().getLecture().getCourse().getOwner();
        assertEquals(owner.getId(), loaded.getId());
        assertEquals(Role.Name.ADMIN, loaded.getRole().getName());
        assertEquals(role.getId(), roles.findByName(Role.Name.ADMIN).orElseThrow().getId());
        assertEquals(owner.getId(), users.findByEmail(owner.getEmail()).orElseThrow().getId());
        assertEquals(NOW, loaded.getCreatedAt());
        assertEquals(course.getId(), courses.findByOwnerIdAndArchivedAtIsNullOrderById(owner.getId()).getFirst().getId());
        assertEquals(lecture.getId(), lectures.findOwnedByCourse(course.getId(), owner.getId()).getFirst().getId());
        assertEquals(pdf.getId(), materials.findOwnedByLecture(lecture.getId(), owner.getId()).getFirst().getId());
    }

    @Test
    void privateResourcesAreScopedAtEveryLevel() {
        for (long owner : new long[]{1, 2}) {
            boolean allowed = owner == 1;
            assertEquals(allowed, courses.findOwnedById(1, owner).isPresent());
            assertEquals(allowed, lectures.findOwnedById(1, owner).isPresent());
            assertEquals(allowed, materials.findOwnedById(1, owner).isPresent());
            assertEquals(allowed, stars.findOwnedById(star.getId(), owner).isPresent());
            assertEquals(allowed, questions.findOwnedById(base.getId(), owner).isPresent());
            assertEquals(allowed, options.findOwnedById(answer.getId(), owner).isPresent());
            assertEquals(allowed, !lectures.findOwnedByCourse(1, owner).isEmpty());
            assertEquals(allowed, !materials.findOwnedByLecture(1, owner).isEmpty());
        }
        User other = users.findById(2L).orElseThrow();
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionAttempt(other, base, answer, "foreign", true, NOW));
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionAttempt(student, base, answer, "inconsistent", false, NOW));
    }

    @Test
    void archivedCourseHidesDescendantsAndPreservesHistory() {
        var reward = ledger.save(PlaytimeTransaction.reward(attempt("one"), "earned", NOW));
        var debit = ledger.save(PlaytimeTransaction.debit(session(1), 4, "used", NOW));
        em.flush();
        sql.update("update courses set archived_at = current_timestamp where id = 1");
        em.clear();
        assertTrue(courses.findOwnedById(1, 1).isEmpty());
        assertTrue(lectures.findOwnedByCourse(1, 1).isEmpty());
        assertTrue(materials.findOwnedByLecture(1, 1).isEmpty());
        assertTrue(stars.findOwnedById(star.getId(), 1).isEmpty());
        assertTrue(questions.findOwnedById(base.getId(), 1).isEmpty());
        assertTrue(options.findOwnedById(answer.getId(), 1).isEmpty());
        var credit = ledger.findById(reward.getId()).orElseThrow();
        assertEquals(1L, credit.getStudent().getId());
        assertEquals(1L, credit.getAttempt().getStudent().getId());
        assertEquals(1L, ledger.findById(debit.getId()).orElseThrow().getGameSession().getStudent().getId());
        assertEquals(6, ledger.balanceSeconds(1));
        assertThrows(DataIntegrityViolationException.class, () -> sql.update("delete from users where id=1"));
        assertThrows(DataIntegrityViolationException.class, () -> sql.update("delete from lecture_materials where id=1"));
        assertThrows(DataIntegrityViolationException.class, () -> sql.update("delete from question_attempts"));
        assertThrows(DataIntegrityViolationException.class, () -> sql.update("delete from game_sessions"));
    }

    @Test
    void parentConstraintsRejectInvalidWrites() {
        assertThrows(DataIntegrityViolationException.class, () -> sql.update("insert into roles(name) values ('STUDENT')"));
        assertThrows(DataIntegrityViolationException.class, () -> sql.update("insert into roles(name) values ('UNKNOWN')"));
        assertThrows(DataIntegrityViolationException.class, () -> sql.update("update users set email='a@example.test' where id=2"));
        assertThrows(DataIntegrityViolationException.class, () -> sql.update("update courses set owner_id=null"));
        assertThrows(DataIntegrityViolationException.class, () -> sql.update("update lectures set course_id=-1"));
        assertThrows(DataIntegrityViolationException.class, () -> sql.update("update lecture_materials set size_bytes=0"));
        assertThrows(DataIntegrityViolationException.class, () -> sql.update("""
                insert into lecture_materials
                    (lecture_id, original_name, storage_key, size_bytes, media_type, generation_status, created_at)
                values (1, 'copy.pdf', 'x', 1, 'application/pdf', 'READY', current_timestamp)
                """));
    }

    private QuestionAttempt attempt(String key) {
        return attempts.save(new QuestionAttempt(student, base, answer, key, true, NOW));
    }

    @Test
    void roundTripHistory() {
        star.activate(base);
        attempt("one");
        question(QuestionKind.VARIANT);
        em.flush();
        em.clear();
        Star loaded = stars.findByMaterialIdAndArchivedAtIsNullOrderById(1).getFirst();
        assertEquals(base.getId(), loaded.getActiveQuestion().getId());
        assertEquals(3, questions.findByStarIdAndKindOrderBySequenceNo(loaded.getId(), QuestionKind.BASE)
                .getFirst().getSourcePage());
        assertEquals(answer.getId(), options.findByQuestionIdOrderByPosition(base.getId()).getFirst().getId());
        QuestionAttempt saved = attempts.findByStudentIdAndRequestKey(1, "one").orElseThrow();
        assertEquals(answer.getId(), saved.getSelectedOption().getId());
        assertEquals(NOW, saved.getSubmittedAt());
        assertEquals(1, attempts.findByStudentIdOrderBySubmittedAtDescIdDesc(1).size());
        assertTrue(attempts.findByStudentIdAndRequestKey(2, "one").isEmpty());
        assertThrows(DataIntegrityViolationException.class,
                () -> sql.update("delete from answer_options where id=?", answer.getId()));
    }

    @Test
    void compositeKeysRejectCrossLinksEvenViaSql() {
        Star other = stars.save(new Star(material, "Diffraction"));
        assertThrows(IllegalArgumentException.class, () -> other.activate(base));
        assertThrows(DataIntegrityViolationException.class,
                () -> sql.update("update stars set active_question_id=? where id=?", base.getId(), other.getId()));
        Question variant = question(QuestionKind.VARIANT);
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionAttempt(student, variant, answer, "one", true, NOW));
        assertThrows(DataIntegrityViolationException.class, () -> sql.update("""
                insert into question_attempts
                    (student_id, question_id, selected_option_id, request_key, is_correct, submitted_at)
                values (1, ?, ?, 'one', true, current_timestamp)
                """, variant.getId(), answer.getId()));
    }

    @Test
    void uniqueSequence() {
        assertThrows(DataIntegrityViolationException.class, () -> question(QuestionKind.BASE));
    }

    @Test
    void uniquePosition() {
        assertThrows(DataIntegrityViolationException.class,
                () -> options.save(new AnswerOption(base, "B", 1, false)));
    }

    @Test
    void uniqueAttemptRequest() {
        attempt("one");
        assertThrows(DataIntegrityViolationException.class, () -> attempt("one"));
    }

    @Test
    void oneRewardDespiteDifferentAttemptsAndKeys() {
        assertEquals(0, ledger.balanceSeconds(1));
        ledger.save(PlaytimeTransaction.reward(attempt("one"), "credit", NOW));
        assertEquals(10, ledger.balanceSeconds(1));
        assertEquals(0, ledger.balanceSeconds(2));
        QuestionAttempt repeat = attempt("two");
        assertThrows(DataIntegrityViolationException.class,
                () -> ledger.save(PlaytimeTransaction.reward(repeat, "another", NOW)));
    }

    @Test
    void noCreditForWrongOrRecovery() {
        AnswerOption wrong = options.save(new AnswerOption(base, "B", 2, false));
        Question recovery = question(QuestionKind.RECOVERY);
        AnswerOption right = options.save(new AnswerOption(recovery, "C", 1, true));
        var first = attempts.save(new QuestionAttempt(student, base, wrong, "one", false, NOW));
        var second = attempts.save(new QuestionAttempt(student, recovery, right, "two", true, NOW));
        assertThrows(IllegalArgumentException.class, () -> PlaytimeTransaction.reward(first, "a", NOW));
        assertThrows(IllegalArgumentException.class, () -> PlaytimeTransaction.reward(second, "b", NOW));
        assertEquals(0, ledger.balanceSeconds(1));
    }

    private GameSession session(long student) {
        return sessions.save(new GameSession(em.getReference(User.class, student), "session", "OPEN", 4, NOW, NOW.plusSeconds(4)));
    }

    @Test
    void sessionRequestsAreStudentScoped() {
        GameSession saved = session(1);
        session(2);
        em.clear();
        assertEquals(saved.getId(), sessions.findByStudentIdAndRequestKey(1, "session").orElseThrow().getId());
        assertEquals(1, sessions.findByStudentIdAndStatusOrderByStartedAtDesc(1, "OPEN").size());
        assertThrows(DataIntegrityViolationException.class, () -> session(1));
    }

    @Test
    void ledgerChecksSignedAmountsAndRequestKeys() {
        ledger.save(PlaytimeTransaction.reward(attempt("one"), "credit", NOW));
        String debit = """
                insert into playtime_transactions
                    (student_id, game_session_id, type, seconds_delta, request_key, created_at)
                values (1, ?, 'DEBIT', ?, ?, current_timestamp)
                """;
        GameSession game = session(1);
        Long id = game.getId();
        assertThrows(DataIntegrityViolationException.class, () -> sql.update(debit, id, 0, "zero"));
        assertThrows(DataIntegrityViolationException.class, () -> sql.update(debit, id, -4, "credit"));
        ledger.save(PlaytimeTransaction.debit(game, 4, "use", NOW));
        assertEquals(6, ledger.balanceSeconds(1));
    }

    @Test
    void creditRequiresTenSecondsAndMatchingStudent() {
        Long attemptId = attempt("one").getId();
        String credit = """
                insert into playtime_transactions
                    (student_id, star_id, attempt_id, type, seconds_delta, request_key, created_at)
                values (?, ?, ?, 'REWARD', ?, 'reward', current_timestamp)
                """;
        assertThrows(DataIntegrityViolationException.class,
                () -> sql.update(credit, 1, star.getId(), attemptId, 11));
        assertThrows(DataIntegrityViolationException.class,
                () -> sql.update(credit, 2, star.getId(), attemptId, 10));
        sql.update(credit, 1, star.getId(), attemptId, 10);
        Star other = stars.save(new Star(material, "Diffraction"));
        assertThrows(DataIntegrityViolationException.class, () -> sql.update(
                credit.replace("'reward'", "'repeat'"), 1, other.getId(), attemptId, 10));
    }
}
