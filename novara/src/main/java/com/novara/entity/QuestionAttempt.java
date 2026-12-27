package com.novara.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Immutable;

import java.sql.Types;
import java.time.Instant;

@Entity
@Immutable
@Table(name = "question_attempts", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"student_id", "request_key"}),
        @UniqueConstraint(columnNames = {"student_id", "id"})
})
public class QuestionAttempt {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false, updatable = false)
    private User student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "selected_option_id", nullable = false)
    private AnswerOption selectedOption;

    @Column(name = "request_key", nullable = false, length = 100)
    private String requestKey;

    @Column(name = "is_correct", nullable = false)
    private boolean correct;

    @Column(name = "submitted_at", nullable = false)
    @JdbcTypeCode(Types.TIMESTAMP)
    private Instant submittedAt;

    protected QuestionAttempt() {
    }

    public QuestionAttempt(User student, Question question, AnswerOption selectedOption,
            String requestKey, boolean correct, Instant submittedAt) {
        if (question != selectedOption.getQuestion()
                && (question.getId() == null || !question.getId().equals(selectedOption.getQuestion().getId()))) {
            throw new IllegalArgumentException("Option belongs to another question");
        }
        User owner = question.getStar().getMaterial().getLecture().getCourse().getOwner();
        if (student != owner && (student.getId() == null || !student.getId().equals(owner.getId()))) {
            throw new IllegalArgumentException("Student does not own this question");
        }
        if (correct != selectedOption.isCorrect()) {
            throw new IllegalArgumentException("Result disagrees with the selected option");
        }
        this.student = student;
        this.question = question;
        this.selectedOption = selectedOption;
        this.requestKey = requestKey;
        this.correct = correct;
        this.submittedAt = submittedAt;
    }

    public Long getId() {
        return id;
    }

    public User getStudent() {
        return student;
    }

    public Question getQuestion() {
        return question;
    }

    public AnswerOption getSelectedOption() {
        return selectedOption;
    }

    public String getRequestKey() {
        return requestKey;
    }

    public boolean isCorrect() {
        return correct;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }
}
