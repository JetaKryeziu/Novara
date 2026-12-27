package com.novara.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "roles")
public class Role {
    public enum Name { STUDENT, ADMIN }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "name", nullable = false, length = 30, unique = true, columnDefinition = "VARCHAR(30)")
    private Name name;

    protected Role() {
    }

    public Role(Name name) {
        this.name = name;
    }

    public Long getId() {
        return id;
    }

    public Name getName() {
        return name;
    }
}
