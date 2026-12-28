package com.novara.repository;

import com.novara.entity.User;
import com.novara.entity.Role;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.Optional;

public interface UserRepository extends Repository<User, Long> {
    User save(User entity);

    Optional<User> findById(Long id);

    Optional<User> findByEmail(String email);

    @Query("select u.role.name from User u where u.id = ?1 and u.email = ?2 and u.enabled = true")
    Optional<Role.Name> findEnabledRole(long id, String email);
}
