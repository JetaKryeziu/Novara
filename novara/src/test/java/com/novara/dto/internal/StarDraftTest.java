package com.novara.dto.internal;

import com.novara.entity.QuestionKind;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.*;

import static com.novara.entity.QuestionKind.*;
import static org.junit.jupiter.api.Assertions.*;

class StarDraftTest {
    private static final String JSON = """
            {
              "concept": "Triangles",
              "questions": [
                {
                  "kind": "BASE", "sequenceNo": 1, "sourcePage": 2, "difficulty": 1,
                  "prompt": "How many sides does a triangle have?",
                  "explanation": "A triangle has three sides.",
                  "options": [
                    {"position": 1, "optionText": "Three", "correct": true},
                    {"position": 2, "optionText": "Four", "correct": false}
                  ]
                },
                {
                  "kind": "RECOVERY", "sequenceNo": 1, "sourcePage": 2, "difficulty": 1,
                  "prompt": "Which shape has three corners?",
                  "explanation": "Each pair of sides of a triangle meets at a corner.",
                  "options": [
                    {"position": 1, "optionText": "Square", "correct": false},
                    {"position": 2, "optionText": "Triangle", "correct": true}
                  ]
                },
                {
                  "kind": "VARIANT", "sequenceNo": 1, "sourcePage": 5, "difficulty": 2,
                  "prompt": "How many straight edges enclose a triangular garden?",
                  "explanation": "The boundary consists of three edges.",
                  "options": [
                    {"position": 1, "optionText": "Five", "correct": false},
                    {"position": 2, "optionText": "Three", "correct": true}
                  ]
                }
              ]
            }
            """;

    private static final List<AnswerOptionDraft> OPTIONS = List.of(
            new AnswerOptionDraft(1, "First choice", true),
            new AnswerOptionDraft(2, "Second choice", false));

    private static StarDraft read(String json) {
        return StarDraftReader.read(json.getBytes(StandardCharsets.UTF_8));
    }

    private static QuestionDraft question(QuestionKind kind, int sequence, String prompt) {
        return new QuestionDraft(kind, sequence, prompt, "Reason", 2, 1, OPTIONS);
    }

    private static void invalidOptions(List<AnswerOptionDraft> options) {
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionDraft(BASE, 1, "Prompt", "Reason", 1, 1, options));
    }

    @Test
    void completeConceptAllowsSequenceOneInEachKindAndSnapshotsInput() {
        var draft = read(JSON);
        assertEquals("Triangles", draft.concept());
        assertEquals(List.of(BASE, RECOVERY, VARIANT), draft.questions().stream().map(QuestionDraft::kind).toList());
        assertTrue(draft.questions().getFirst().options().getFirst().correct());
        assertSame(draft, draft.requireSourcePages(Set.of(2, 5)));
        var mutable = new ArrayList<>(draft.questions());
        var copy = new StarDraft(draft.concept(), mutable);
        mutable.clear();
        assertEquals(draft, copy);
        assertThrows(UnsupportedOperationException.class, () -> copy.questions().getFirst().options().clear());
    }

    @Test
    void eachKindIsRequiredEvenWhenThreeQuestionsRemain() {
        for (var missing : QuestionKind.values()) {
            var questions = new ArrayList<>(read(JSON).questions());
            questions.removeIf(q -> q.kind() == missing);
            questions.add(question(missing == VARIANT ? RECOVERY : VARIANT, 2, "Additional prompt"));
            assertThrows(IllegalArgumentException.class, () -> new StarDraft("Concept", questions));
        }
    }

    @Test
    void rejectsSecondBaseDuplicateSequenceAndNormalizedPrompt() {
        var valid = read(JSON);
        for (var extra : List.of(question(BASE, 2, "New base"), question(VARIANT, 1, "New variant"),
                question(VARIANT, 2, "  HOW many  sides does a TRIANGLE have? "))) {
            var questions = new ArrayList<>(valid.questions());
            questions.add(extra);
            assertThrows(IllegalArgumentException.class, () -> new StarDraft("Concept", questions));
        }
    }

    @Test
    void everyQuestionRequiresExactlyOneExplicitCorrectOption() {
        for (boolean flag : List.of(false, true)) {
            invalidOptions(List.of(new AnswerOptionDraft(1, "A", flag), new AnswerOptionDraft(2, "B", flag)));
        }
        assertThrows(IllegalArgumentException.class, () -> new AnswerOptionDraft(1, "A", null));
        assertThrows(IllegalArgumentException.class, () -> read(JSON.replace(", \"correct\": false", "")));
    }

    @Test
    void rejectsInvalidPositionsBlankAndNormalizedDuplicateOptions() {
        var first = OPTIONS.getFirst();
        invalidOptions(List.of(first, new AnswerOptionDraft(1, "Different", false)));
        invalidOptions(List.of(first, new AnswerOptionDraft(2, "ＦIRST\u00a0  choice", false)));
        assertThrows(IllegalArgumentException.class, () -> new AnswerOptionDraft(0, "A", true));
        for (String blank : List.of("", "  ", "\u200b", "\n\t")) {
            assertThrows(IllegalArgumentException.class, () -> new AnswerOptionDraft(1, blank, true));
        }
        invalidOptions(List.of(first));
        invalidOptions(null);
        invalidOptions(Arrays.asList(first, null));
    }

    @Test
    void pageMembershipIsCheckedAgainstExactTrustedSet() {
        var draft = read(JSON);
        assertThrows(IllegalArgumentException.class, () -> draft.requireSourcePages(Set.of(2, 6)));
        assertThrows(IllegalArgumentException.class, () -> draft.requireSourcePages(Set.of()));
        assertThrows(IllegalArgumentException.class, () -> draft.requireSourcePages(null));
        for (int page : List.of(0, -1)) {
            assertThrows(IllegalArgumentException.class,
                    () -> new QuestionDraft(BASE, 1, "Prompt", "Reason", page, 1, OPTIONS));
        }
    }

    @Test
    void incompleteAndNonPositiveFieldsFailBeforePersistence() {
        assertThrows(IllegalArgumentException.class, () -> new StarDraft(" ", read(JSON).questions()));
        assertThrows(IllegalArgumentException.class, () -> new StarDraft("Concept", null));
        assertThrows(IllegalArgumentException.class, () -> new StarDraft("Concept", Arrays.asList(null, null, null)));
        assertThrows(IllegalArgumentException.class, () -> question(null, 1, "Prompt"));
        assertThrows(IllegalArgumentException.class, () -> question(BASE, 0, "Prompt"));
        assertThrows(IllegalArgumentException.class, () -> question(BASE, 1, " "));
        assertThrows(IllegalArgumentException.class, () -> new QuestionDraft(BASE, 1, "Q", null, 1, 1, OPTIONS));
        assertThrows(IllegalArgumentException.class, () -> new QuestionDraft(BASE, 1, "Q", "E", 1, 0, OPTIONS));
    }

    @Test
    void boundsApplyToTextListsAndEncodedPayload() {
        var draft = read(JSON);
        assertThrows(IllegalArgumentException.class, () -> new StarDraft("x".repeat(256), draft.questions()));
        assertThrows(IllegalArgumentException.class, () -> question(BASE, 1, "x".repeat(2001)));
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionDraft(BASE, 1, "Q", "x".repeat(4001), 1, 1, OPTIONS));
        assertThrows(IllegalArgumentException.class, () -> new AnswerOptionDraft(1, "x".repeat(501), true));
        var questions = new ArrayList<>(draft.questions());
        for (int i = 2; i <= 11; i++) {
            questions.add(question(VARIANT, i, "Prompt " + i));
        }
        assertThrows(IllegalArgumentException.class, () -> new StarDraft("Concept", questions));
        var options = new ArrayList<>(OPTIONS);
        for (int i = 3; i <= 9; i++) {
            options.add(new AnswerOptionDraft(i, "Choice " + i, false));
        }
        invalidOptions(options);
        assertThrows(IllegalArgumentException.class, () -> read(JSON + " ".repeat(256 * 1024)));
    }

    @Test
    void malformedJsonAndInjectedIdsFailWithoutEchoingSource() {
        for (var invalid : List.of("null", "{}", JSON + JSON, JSON.replace("\"BASE\"", "0"),
                JSON.replace("\"Triangles\"", "123"), JSON.replace("\"Triangles\"", "\"X\", \"concept\": \"Y\""),
                JSON.replace("\"concept\"", "\"starId\": 7, \"concept\""),
                JSON.replace("\"correct\": true", "\"correct\": \"true\""),
                JSON.replace("\"difficulty\": 1", "\"difficulty\": 1.5"))) {
            var failure = assertThrows(IllegalArgumentException.class, () -> read(invalid));
            assertFalse(failure.getMessage().contains("Triangles"));
            assertNull(failure.getCause());
        }
    }

    @Test
    void internalCorrectnessAndExplanationAreWriteOnly() {
        var draft = read(JSON);
        var output = JsonMapper.builder().build().writeValueAsString(draft);
        assertFalse(output.contains("\"correct\""));
        assertFalse(output.contains("\"explanation\""));
        assertFalse(draft.toString().contains("Triangles"));
    }
}
