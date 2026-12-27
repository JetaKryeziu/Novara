package com.novara.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@org.hibernate.annotations.Check(constraints = "position >= 1")
@Table(name = "answer_options", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"question_id", "position"}),
        @UniqueConstraint(columnNames = {"question_id", "id"})
})
public class AnswerOption {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(name = "option_text", nullable = false, columnDefinition = "TEXT")
    private String optionText;

    @Column(name = "position", nullable = false)
    private int position;

    @Column(name = "is_correct", nullable = false)
    private boolean correct;

    protected AnswerOption() {
    }

    public AnswerOption(Question question, String optionText, int position,
            boolean correct) {
        this.question = question;
        this.optionText = optionText;
        this.position = position;
        this.correct = correct;
    }

    public Long getId() {
        return id;
    }

    public Question getQuestion() {
        return question;
    }

    public String getOptionText() {
        return optionText;
    }

    public int getPosition() {
        return position;
    }

    public boolean isCorrect() {
        return correct;
    }
}
