package com.novara.service;

import com.novara.dto.AnswerOptionResponse;
import com.novara.dto.QuestionResponse;
import com.novara.entity.AnswerOption;
import com.novara.entity.Question;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

/** Project an already-authorized question and its persisted options before grading. */
@Component
public class QuestionResponseMapper {
    public QuestionResponse toResponse(Question question, List<AnswerOption> options) {
        if (question == null || question.getId() == null || question.getId() <= 0
                || options == null || options.size() < 2) {
            throw new IllegalArgumentException("Incomplete question");
        }
        for (var option : options) {
            if (option == null || option.getId() == null || option.getId() <= 0
                    || option.getQuestion() == null || !question.getId().equals(option.getQuestion().getId())) {
                throw new IllegalArgumentException("Invalid question option");
            }
        }
        var choices = options.stream()
                .sorted(Comparator.comparingInt(AnswerOption::getPosition))
                .map(option -> new AnswerOptionResponse(option.getId(), option.getOptionText()))
                .toList();
        return new QuestionResponse(question.getId(), question.getPrompt(), choices);
    }
}
