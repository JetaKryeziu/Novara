package com.novara.repository;

import com.novara.entity.Lecture;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

public interface LectureRepository extends Repository<Lecture, Long> {
    Lecture save(Lecture entity);

    Optional<Lecture> findById(Long id);

    @Query("""
            select r from Lecture r
            where r.course.id = ?1 and r.course.owner.id = ?2
              and r.archivedAt is null
              and r.course.archivedAt is null
            order by r.id
            """)
    List<Lecture> findOwnedByCourse(long courseId, long ownerId);

    @Query("""
            select r from Lecture r
            where r.id = ?1 and r.course.owner.id = ?2
              and r.archivedAt is null
              and r.course.archivedAt is null
            """)
    Optional<Lecture> findOwnedById(long id, long ownerId);
}
