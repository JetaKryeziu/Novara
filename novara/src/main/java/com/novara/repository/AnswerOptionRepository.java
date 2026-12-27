package com.novara.repository;

import com.novara.entity.AnswerOption;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

public interface AnswerOptionRepository extends Repository<AnswerOption, Long> {
    AnswerOption save(AnswerOption entity);

    Optional<AnswerOption> findById(Long id);

    List<AnswerOption> findByQuestionIdOrderByPosition(long questionId);

    @Query("""
            select r from AnswerOption r
            where r.id = ?1 and r.question.star.material.lecture.course.owner.id = ?2
              and r.question.star.archivedAt is null
              and r.question.star.material.archivedAt is null
              and r.question.star.material.lecture.archivedAt is null
              and r.question.star.material.lecture.course.archivedAt is null
            """)
    Optional<AnswerOption> findOwnedById(long id, long ownerId);
}
