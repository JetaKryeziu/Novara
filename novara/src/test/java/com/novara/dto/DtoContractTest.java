package com.novara.dto;

import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class DtoContractTest {
    private final JsonMapper json;
    private final Validator validator;

    @Autowired
    DtoContractTest(JsonMapper json, Validator validator) {
        this.json = json;
        this.validator = validator;
    }

    @Test
    void minimalSubmissionBindsAndAcceptsTheDatabaseKeyLimit() {
        var submission = json.readValue("""
                {"questionId":7,"selectedOptionId":9,"requestKey":"attempt-1"}
                """, AnswerSubmission.class);
        assertEquals(new AnswerSubmission(7L, 9L, "attempt-1"), submission);
        assertTrue(validator.validate(submission).isEmpty());
        assertTrue(validator.validate(new AnswerSubmission(7L, 9L, "x".repeat(100))).isEmpty());
    }

    @Test
    void missingOrInvalidFieldsFailValidation() {
        for (var invalid : List.of(
                new AnswerSubmission(null, null, null),
                new AnswerSubmission(0L, -1L, "  "),
                new AnswerSubmission(-1L, 0L, "x".repeat(101)))) {
            var fields = validator.validate(invalid).stream()
                    .map(v -> v.getPropertyPath().toString()).collect(Collectors.toSet());
            assertEquals(Set.of("questionId", "selectedOptionId", "requestKey"), fields);
        }
    }

    @Test
    void rejectsServerOwnedFieldsEvenOnAnOtherwiseValidSubmission() {
        for (String extra : List.of("\"studentId\":1", "\"correct\":true", "\"isCorrect\":true",
                "\"awardedSeconds\":10", "\"ownerId\":4", "\"starId\":2")) {
            String input = """
                    {"questionId":7,"selectedOptionId":9,"requestKey":"attempt-1",%s}
                    """.formatted(extra);
            assertThrows(JacksonException.class, () -> json.readValue(input, AnswerSubmission.class), extra);
        }
    }

    @Test
    void publicQuestionHasOnlyDisplayFieldsAndSnapshotsOptions() {
        var options = new ArrayList<>(List.of(new AnswerOptionResponse(9, "A")));
        var question = new QuestionResponse(7, "Choose", options);
        options.clear();
        assertThrows(UnsupportedOperationException.class, () -> question.options().clear());
        assertEquals(json.readTree("""
                {"id":7,"prompt":"Choose","options":[{"id":9,"text":"A"}]}
                """), json.readTree(json.writeValueAsString(question)));
    }

    @Test
    void errorContractOnlyProvidesStableCodeAndPublicMessage() {
        assertEquals(json.readTree("""
                {"code":"NOT_FOUND","message":"Resource unavailable."}
                """), json.readTree(json.writeValueAsString(new ApiError(ApiError.Code.NOT_FOUND))));
        for (var code : ApiError.Code.values()) {
            assertFalse(new ApiError(code).message().isBlank());
        }
    }
}
