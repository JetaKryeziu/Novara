package com.novara.dto.internal;

import com.fasterxml.jackson.annotation.JsonProperty;

public record AnswerOptionDraft(int position, String optionText,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) Boolean correct) {
    public AnswerOptionDraft {
        DraftRules.require(position > 0, "Invalid option position");
        optionText = DraftRules.text(optionText, 500, "option text");
        DraftRules.require(correct != null, "Missing correctness flag");
    }

    @Override
    public String toString() {
        return "AnswerOptionDraft[redacted]";
    }
}
