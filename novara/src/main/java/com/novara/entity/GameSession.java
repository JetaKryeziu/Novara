package com.novara.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Check;

import java.sql.Types;
import java.time.Instant;

@Entity
@Check(constraints = "allocated_seconds > 0")
@Table(name = "game_sessions", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"student_id", "request_key"}),
        @UniqueConstraint(columnNames = {"student_id", "id"})
})
public class GameSession {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false, updatable = false)
    private User student;

    @Column(name = "request_key", nullable = false, length = 100)
    private String requestKey;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "allocated_seconds", nullable = false)
    private int allocatedSeconds;

    @Column(name = "started_at", nullable = false)
    @JdbcTypeCode(Types.TIMESTAMP)
    private Instant startedAt;

    @Column(name = "expires_at", nullable = false)
    @JdbcTypeCode(Types.TIMESTAMP)
    private Instant expiresAt;

    @Column(name = "closed_at")
    @JdbcTypeCode(Types.TIMESTAMP)
    private Instant closedAt;

    protected GameSession() {
    }

    public GameSession(User student, String requestKey, String status,
            int allocatedSeconds, Instant startedAt, Instant expiresAt) {
        this.student = student;
        this.requestKey = requestKey;
        this.status = status;
        this.allocatedSeconds = allocatedSeconds;
        this.startedAt = startedAt;
        this.expiresAt = expiresAt;
    }

    public Long getId() {
        return id;
    }

    public User getStudent() {
        return student;
    }

    public String getRequestKey() {
        return requestKey;
    }

    public String getStatus() {
        return status;
    }

    public int getAllocatedSeconds() {
        return allocatedSeconds;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getClosedAt() {
        return closedAt;
    }
}
