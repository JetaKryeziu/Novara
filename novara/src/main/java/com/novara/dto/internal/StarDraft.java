package com.novara.dto.internal;

import com.novara.entity.QuestionKind;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public record StarDraft(String concept, List<QuestionDraft> questions) {
    public StarDraft {
        concept = DraftRules.text(concept, 255, "concept");
        questions = DraftRules.snapshot(questions, 3, 12, "questions");
        var sequences = new EnumMap<QuestionKind, Set<Integer>>(QuestionKind.class);
        var prompts = new HashSet<String>();
        for (var question : questions) {
            var numbers = sequences.computeIfAbsent(question.kind(), ignored -> new HashSet<>());
            DraftRules.require(numbers.add(question.sequenceNo()), "Duplicate sequence within question kind");
            DraftRules.require(prompts.add(DraftRules.normalized(question.prompt())), "Duplicate prompt");
        }
        DraftRules.require(sequences.getOrDefault(QuestionKind.BASE, Set.of()).size() == 1,
                "Expected one base question");
        DraftRules.require(sequences.containsKey(QuestionKind.RECOVERY), "Missing recovery question");
        DraftRules.require(sequences.containsKey(QuestionKind.VARIANT), "Missing variant question");
    }

    public StarDraft requireSourcePages(Set<Integer> availablePages) {
        DraftRules.require(availablePages != null, "Missing trusted pages");
        for (var question : questions) {
            DraftRules.require(availablePages.contains(question.sourcePage()), "Unavailable source page");
        }
        return this;
    }

    @Override
    public String toString() {
        return "StarDraft[redacted]";
    }
}
