package com.novara.repository;

import com.novara.entity.QuestionAttempt;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

public interface QuestionAttemptRepository extends Repository<QuestionAttempt, Long> {
    QuestionAttempt save(QuestionAttempt entity);

    Optional<QuestionAttempt> findById(Long id);

    @Query("""
            select a from QuestionAttempt a
            where a.id = ?1 and a.student.id = ?2
              and a.question.star.material.lecture.course.owner.id = ?2
              and a.selectedOption.question.id = a.question.id
              and a.question.star.archivedAt is null
              and a.question.star.material.archivedAt is null
              and a.question.star.material.lecture.archivedAt is null
              and a.question.star.material.lecture.course.archivedAt is null
            """)
    Optional<QuestionAttempt> findOwnedById(long id, long studentId);

    Optional<QuestionAttempt> findByStudentIdAndRequestKey(long studentId, String requestKey);

    List<QuestionAttempt> findByStudentIdOrderBySubmittedAtDescIdDesc(long studentId);
}
