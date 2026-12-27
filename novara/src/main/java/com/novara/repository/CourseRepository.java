package com.novara.repository;

import com.novara.entity.Course;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

public interface CourseRepository extends Repository<Course, Long> {
    Course save(Course entity);

    Optional<Course> findById(Long id);

    List<Course> findByOwnerIdAndArchivedAtIsNullOrderById(long ownerId);

    @Query("""
            select r from Course r
            where r.id = ?1 and r.owner.id = ?2
              and r.archivedAt is null
            """)
    Optional<Course> findOwnedById(long id, long ownerId);
}
