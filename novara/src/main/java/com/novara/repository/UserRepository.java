package com.novara.repository;

import com.novara.entity.User;
import org.springframework.data.repository.Repository;

import java.util.Optional;

public interface UserRepository extends Repository<User, Long> {
    User save(User entity);

    Optional<User> findById(Long id);

    Optional<User> findByEmail(String email);
}
