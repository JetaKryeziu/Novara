package com.novara.repository;

import com.novara.entity.LectureMaterial;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

public interface LectureMaterialRepository extends Repository<LectureMaterial, Long> {
    LectureMaterial save(LectureMaterial entity);

    Optional<LectureMaterial> findById(Long id);

    @Query("""
            select r from LectureMaterial r
            where r.lecture.id = ?1 and r.lecture.course.owner.id = ?2
              and r.archivedAt is null
              and r.lecture.archivedAt is null
              and r.lecture.course.archivedAt is null
            order by r.id
            """)
    List<LectureMaterial> findOwnedByLecture(long lectureId, long ownerId);

    @Query("""
            select r from LectureMaterial r
            where r.id = ?1 and r.lecture.course.owner.id = ?2
              and r.archivedAt is null
              and r.lecture.archivedAt is null
              and r.lecture.course.archivedAt is null
            """)
    Optional<LectureMaterial> findOwnedById(long id, long ownerId);
}
