package com.novara.repository;

import com.novara.entity.QuestionAttempt;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

public interface QuestionAttemptRepository extends Repository<QuestionAttempt, Long> {
    QuestionAttempt save(QuestionAttempt entity);

    Optional<QuestionAttempt> findById(Long id);

    Optional<QuestionAttempt> findByStudentIdAndRequestKey(long studentId, String requestKey);

    List<QuestionAttempt> findByStudentIdOrderBySubmittedAtDescIdDesc(long studentId);
}
