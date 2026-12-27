package com.novara.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.Check;

@Entity
@Immutable
@Check(constraints = "sequence_no >= 1 and source_page >= 1 and difficulty >= 1")
@Table(name = "questions", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"star_id", "kind", "sequence_no"}),
        @UniqueConstraint(columnNames = {"star_id", "id"})
})
public class Question {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "star_id", nullable = false)
    private Star star;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, length = 15, columnDefinition = "VARCHAR(15)")
    private QuestionKind kind;

    @Column(name = "sequence_no", nullable = false)
    private int sequenceNo;

    @Column(name = "prompt", nullable = false, columnDefinition = "TEXT")
    private String prompt;

    @Column(name = "explanation", nullable = false, columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "source_page", nullable = false)
    private int sourcePage;

    @Column(name = "difficulty", nullable = false)
    private int difficulty;

    protected Question() {
    }

    public Question(Star star, QuestionKind kind, int sequenceNo,
            String prompt, String explanation, int sourcePage,
            int difficulty) {
        this.star = star;
        this.kind = kind;
        this.sequenceNo = sequenceNo;
        this.prompt = prompt;
        this.explanation = explanation;
        this.sourcePage = sourcePage;
        this.difficulty = difficulty;
    }

    public Long getId() {
        return id;
    }

    public Star getStar() {
        return star;
    }

    public QuestionKind getKind() {
        return kind;
    }

    public int getSequenceNo() {
        return sequenceNo;
    }

    public String getPrompt() {
        return prompt;
    }

    public String getExplanation() {
        return explanation;
    }

    public int getSourcePage() {
        return sourcePage;
    }

    public int getDifficulty() {
        return difficulty;
    }
}
