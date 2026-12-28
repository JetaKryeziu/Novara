package com.novara.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record AnswerSubmission(
        @NotNull @Positive Long questionId,
        @NotNull @Positive Long selectedOptionId,
        @NotBlank @Size(max = 100) String requestKey) {

    // Keep this input strict even if other endpoints tolerate extra JSON fields.
    @JsonAnySetter
    private void rejectUnknownField(String name, Object value) {
        throw new IllegalArgumentException("Unsupported answer submission field");
    }
}
