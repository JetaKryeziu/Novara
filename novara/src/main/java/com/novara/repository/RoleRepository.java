package com.novara.repository;

import com.novara.entity.Role;
import org.springframework.data.repository.Repository;

import java.util.Optional;

public interface RoleRepository extends Repository<Role, Long> {
    Role save(Role entity);

    Optional<Role> findById(Long id);

    Optional<Role> findByName(Role.Name name);
}
