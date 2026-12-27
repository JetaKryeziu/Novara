package com.novara.repository;

import com.novara.entity.Question;
import com.novara.entity.QuestionKind;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

public interface QuestionRepository extends Repository<Question, Long> {
    Question save(Question entity);

    Optional<Question> findById(Long id);

    List<Question> findByStarIdAndKindOrderBySequenceNo(long starId, QuestionKind kind);

    @Query("""
            select r from Question r
            where r.id = ?1 and r.star.material.lecture.course.owner.id = ?2
              and r.star.archivedAt is null
              and r.star.material.archivedAt is null
              and r.star.material.lecture.archivedAt is null
              and r.star.material.lecture.course.archivedAt is null
            """)
    Optional<Question> findOwnedById(long id, long ownerId);
}
