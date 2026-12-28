package com.novara.dto.internal;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.novara.entity.QuestionKind;

import java.util.HashSet;
import java.util.List;

public record QuestionDraft(QuestionKind kind, int sequenceNo, String prompt,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String explanation,
        int sourcePage, int difficulty, List<AnswerOptionDraft> options) {

    public QuestionDraft {
        DraftRules.require(kind != null, "Missing question kind");
        DraftRules.require(sequenceNo > 0, "Invalid sequence number");
        DraftRules.require(sourcePage > 0, "Invalid source page");
        DraftRules.require(difficulty > 0, "Invalid difficulty");
        prompt = DraftRules.text(prompt, 2000, "prompt");
        explanation = DraftRules.text(explanation, 4000, "explanation");
        options = DraftRules.snapshot(options, 2, 8, "options");

        var positions = new HashSet<Integer>();
        var texts = new HashSet<String>();
        int correctCount = 0;
        for (var option : options) {
            DraftRules.require(positions.add(option.position()), "Duplicate option position");
            DraftRules.require(texts.add(DraftRules.normalized(option.optionText())), "Duplicate option text");
            if (option.correct()) {
                correctCount++;
            }
        }
        DraftRules.require(correctCount == 1, "Expected one correct answer");
    }

    @Override
    public String toString() {
        return "QuestionDraft[redacted]";
    }
}
