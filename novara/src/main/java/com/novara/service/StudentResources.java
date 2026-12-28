package com.novara.service;

import com.novara.entity.*;
import com.novara.repository.*;
import com.novara.security.CurrentAccount;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

// Return managed objects only to the calling feature service, inside its transaction.
@Service
@PreAuthorize("hasRole('STUDENT')")
@Transactional(propagation = Propagation.MANDATORY)
public class StudentResources {
    private final CurrentAccount accounts;
    private final CourseRepository courses;
    private final LectureRepository lectures;
    private final LectureMaterialRepository materials;
    private final StarRepository stars;
    private final QuestionRepository questions;
    private final AnswerOptionRepository options;
    private final QuestionAttemptRepository attempts;
    private final PlaytimeTransactionRepository ledger;
    private final GameSessionRepository sessions;

    public StudentResources(CurrentAccount accounts, CourseRepository courses, LectureRepository lectures,
                            LectureMaterialRepository materials, StarRepository stars, QuestionRepository questions,
                            AnswerOptionRepository options, QuestionAttemptRepository attempts,
                            PlaytimeTransactionRepository ledger, GameSessionRepository sessions) {
        this.accounts = accounts;
        this.courses = courses;
        this.lectures = lectures;
        this.materials = materials;
        this.stars = stars;
        this.questions = questions;
        this.options = options;
        this.attempts = attempts;
        this.ledger = ledger;
        this.sessions = sessions;
    }

    public Course course(long id) {
        return courses.findOwnedById(id, studentId()).orElseThrow(StudentResources::missing);
    }

    public Lecture lecture(long id) {
        return lectures.findOwnedById(id, studentId()).orElseThrow(StudentResources::missing);
    }

    public LectureMaterial material(long id) {
        return materials.findOwnedById(id, studentId()).orElseThrow(StudentResources::missing);
    }

    public Star star(long id) {
        return stars.findOwnedById(id, studentId()).orElseThrow(StudentResources::missing);
    }

    public Question question(long id) {
        return questions.findOwnedById(id, studentId()).orElseThrow(StudentResources::missing);
    }

    public AnswerOption option(long id) {
        return options.findOwnedById(id, studentId()).orElseThrow(StudentResources::missing);
    }

    public QuestionAttempt attempt(long id) {
        return attempts.findOwnedById(id, studentId()).orElseThrow(StudentResources::missing);
    }

    public GameSession session(long id) {
        return sessions.findByIdAndStudentId(id, studentId()).orElseThrow(StudentResources::missing);
    }

    public PlaytimeTransaction transaction(long id) {
        long student = studentId();
        var entry = ledger.findByIdAndStudentId(id, student).orElseThrow(StudentResources::missing);
        if (entry.getType() == TransactionType.REWARD) {
            attempts.findOwnedById(entry.getAttempt().getId(), student)
                    .filter(a -> a.getQuestion().getStar().getId().equals(entry.getStar().getId()))
                    .orElseThrow(StudentResources::missing);
        } else {
            sessions.findByIdAndStudentId(entry.getGameSession().getId(), student)
                    .orElseThrow(StudentResources::missing);
        }
        return entry;
    }

    private long studentId() {
        return accounts.require(Role.Name.STUDENT).id();
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
