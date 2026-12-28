package com.novara.dto;

import java.util.List;

public record QuestionResponse(long id, String prompt, List<AnswerOptionResponse> options) {
    public QuestionResponse {
        options = List.copyOf(options);
    }
}
