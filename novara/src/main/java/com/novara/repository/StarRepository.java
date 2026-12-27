package com.novara.repository;

import com.novara.entity.Star;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

public interface StarRepository extends Repository<Star, Long> {
    Star save(Star entity);

    Optional<Star> findById(Long id);

    List<Star> findByMaterialIdAndArchivedAtIsNullOrderById(long materialId);

    @Query("""
            select r from Star r
            where r.id = ?1 and r.material.lecture.course.owner.id = ?2
              and r.archivedAt is null
              and r.material.archivedAt is null
              and r.material.lecture.archivedAt is null
              and r.material.lecture.course.archivedAt is null
            """)
    Optional<Star> findOwnedById(long id, long ownerId);
}
