-- N04 v0.1. Review the shared column contract with Vesa before applying.
CREATE TABLE roles (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(30) NOT NULL UNIQUE,
    CHECK (name IN ('STUDENT', 'ADMIN'))
);

CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    role_id BIGINT NOT NULL,
    email VARCHAR(254) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    display_name VARCHAR(120) NOT NULL,
    enabled BOOLEAN NOT NULL,
    created_at DATETIME(6) NOT NULL,
    FOREIGN KEY (role_id) REFERENCES roles(id)
);

CREATE TABLE courses (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner_id BIGINT NOT NULL,
    name VARCHAR(180) NOT NULL,
    archived_at DATETIME(6),
    FOREIGN KEY (owner_id) REFERENCES users(id)
);

CREATE TABLE lectures (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    course_id BIGINT NOT NULL,
    title VARCHAR(180) NOT NULL,
    archived_at DATETIME(6),
    FOREIGN KEY (course_id) REFERENCES courses(id)
);

CREATE TABLE lecture_materials (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    lecture_id BIGINT NOT NULL,
    original_name VARCHAR(255) NOT NULL,
    storage_key VARCHAR(255) NOT NULL UNIQUE,
    size_bytes BIGINT NOT NULL CHECK (size_bytes > 0),
    media_type VARCHAR(100) NOT NULL,
    generation_status VARCHAR(25) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    archived_at DATETIME(6),
    FOREIGN KEY (lecture_id) REFERENCES lectures(id)
);
