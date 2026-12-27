package com.novara.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;

import java.sql.Types;
import java.time.Instant;

@Entity
@Table(name = "stars")
public class Star {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "material_id", nullable = false, updatable = false)
    private LectureMaterial material;

    @Column(name = "concept", nullable = false)
    private String concept;

    @Enumerated(EnumType.STRING)
    @Column(name = "state", nullable = false, length = 25, columnDefinition = "VARCHAR(25)")
    private StarState state;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "active_question_id")
    private Question activeQuestion;

    @Column(name = "mastered_at")
    @JdbcTypeCode(Types.TIMESTAMP)
    private Instant masteredAt;

    @Column(name = "archived_at")
    @JdbcTypeCode(Types.TIMESTAMP)
    private Instant archivedAt;

    protected Star() {
    }

    public Star(LectureMaterial material, String concept) {
        this.material = material;
        this.concept = concept;
        this.state = StarState.LOCKED;
    }

    public void activate(Question question) {
        if (question.getStar() != this && (id == null || !id.equals(question.getStar().getId()))) {
            throw new IllegalArgumentException("Question belongs to another star");
        }
        activeQuestion = question;
    }

    public Long getId() {
        return id;
    }

    public LectureMaterial getMaterial() {
        return material;
    }

    public String getConcept() {
        return concept;
    }

    public StarState getState() {
        return state;
    }

    public Question getActiveQuestion() {
        return activeQuestion;
    }

    public Instant getMasteredAt() {
        return masteredAt;
    }

    public Instant getArchivedAt() {
        return archivedAt;
    }
}
