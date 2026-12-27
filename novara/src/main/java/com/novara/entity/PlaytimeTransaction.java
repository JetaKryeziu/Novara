package com.novara.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.Check;

import java.sql.Types;
import java.time.Instant;

@Entity
@Immutable
@Check(constraints = "(type = 'REWARD' and seconds_delta = 10 and star_id is not null and attempt_id is not null and game_session_id is null)"
        + " or (type = 'DEBIT' and seconds_delta < 0 and star_id is null and attempt_id is null and game_session_id is not null)")
@Table(name = "playtime_transactions", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"student_id", "request_key"}),
        @UniqueConstraint(columnNames = {"student_id", "star_id"}),
        @UniqueConstraint(columnNames = {"attempt_id"})
})
public class PlaytimeTransaction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false, updatable = false)
    private User student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "star_id")
    private Star star;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "attempt_id")
    private QuestionAttempt attempt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "game_session_id")
    private GameSession gameSession;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 25, columnDefinition = "VARCHAR(25)")
    private TransactionType type;

    @Column(name = "seconds_delta", nullable = false)
    private int secondsDelta;

    @Column(name = "request_key", nullable = false, length = 100)
    private String requestKey;

    @Column(name = "created_at", nullable = false)
    @JdbcTypeCode(Types.TIMESTAMP)
    private Instant createdAt;

    protected PlaytimeTransaction() {
    }

    private PlaytimeTransaction(User student, Star star, QuestionAttempt attempt,
            GameSession gameSession, TransactionType type, int secondsDelta,
            String requestKey, Instant createdAt) {
        this.student = student;
        this.star = star;
        this.attempt = attempt;
        this.gameSession = gameSession;
        this.type = type;
        this.secondsDelta = secondsDelta;
        this.requestKey = requestKey;
        this.createdAt = createdAt;
    }

    public static PlaytimeTransaction reward(QuestionAttempt attempt, String requestKey, Instant createdAt) {
        Question question = attempt.getQuestion();
        if (!attempt.isCorrect() || question.getKind() == QuestionKind.RECOVERY) {
            throw new IllegalArgumentException("Attempt is ineligible for mastery credit");
        }
        return new PlaytimeTransaction(attempt.getStudent(), question.getStar(), attempt, null,
                TransactionType.REWARD, 10, requestKey, createdAt);
    }

    public static PlaytimeTransaction debit(GameSession session, int seconds, String requestKey, Instant createdAt) {
        if (seconds <= 0) {
            throw new IllegalArgumentException("Debit must consume a positive number of seconds");
        }
        return new PlaytimeTransaction(session.getStudent(), null, null, session,
                TransactionType.DEBIT, -seconds, requestKey, createdAt);
    }

    public Long getId() {
        return id;
    }

    public User getStudent() {
        return student;
    }

    public Star getStar() {
        return star;
    }

    public QuestionAttempt getAttempt() {
        return attempt;
    }

    public GameSession getGameSession() {
        return gameSession;
    }

    public TransactionType getType() {
        return type;
    }

    public int getSecondsDelta() {
        return secondsDelta;
    }

    public String getRequestKey() {
        return requestKey;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
