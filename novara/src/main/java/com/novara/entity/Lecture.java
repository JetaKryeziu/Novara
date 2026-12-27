package com.novara.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;

import java.sql.Types;
import java.time.Instant;

@Entity
@Table(name = "lectures")
public class Lecture {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @Column(name = "title", nullable = false, length = 180)
    private String title;

    @JdbcTypeCode(Types.TIMESTAMP)
    @Column(name = "archived_at")
    private Instant archivedAt;

    protected Lecture() {
    }

    public Lecture(Course course, String title) {
        this.course = course;
        this.title = title;
    }

    public Long getId() {
        return id;
    }

    public Course getCourse() {
        return course;
    }

    public String getTitle() {
        return title;
    }

    public Instant getArchivedAt() {
        return archivedAt;
    }
}
