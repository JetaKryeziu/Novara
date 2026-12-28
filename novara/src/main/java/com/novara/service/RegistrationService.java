package com.novara.service;

import com.novara.dto.RegistrationRequest;
import com.novara.entity.Role;
import com.novara.entity.User;
import com.novara.repository.RoleRepository;
import com.novara.repository.UserRepository;
import jakarta.validation.Validator;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

@Service
public class RegistrationService {
    public enum Result { CREATED, INVALID_INPUT, UNAVAILABLE }

    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder encoder;
    private final Validator validator;
    private final TransactionTemplate transaction;

    public RegistrationService(UserRepository users, RoleRepository roles, PasswordEncoder encoder,
                               Validator validator, PlatformTransactionManager manager) {
        this.users = users;
        this.roles = roles;
        this.encoder = encoder;
        this.validator = validator;
        this.transaction = new TransactionTemplate(manager);
    }

    public Result register(RegistrationRequest request) {
        return create(request, Role.Name.STUDENT);
    }

    Result provisionAdministrator(RegistrationRequest request) {
        return create(request, Role.Name.ADMIN);
    }

    private Result create(RegistrationRequest request, Role.Name roleName) {
        if (request == null || !validator.validate(request).isEmpty()) {
            return Result.INVALID_INPUT;
        }
        String password = request.password();
        if (password.length() > 72 || password.codePointCount(0, password.length()) < 15
                || password.getBytes(StandardCharsets.UTF_8).length > 72
                || !StandardCharsets.UTF_8.newEncoder().canEncode(password)) {
            return Result.INVALID_INPUT;
        }

        // Do expensive work before opening the transaction, including for duplicates.
        String hash = encoder.encode(password);
        try {
            return transaction.execute(status -> {
                if (users.findByEmail(request.email()).isPresent()) {
                    return Result.UNAVAILABLE;
                }
                Role role = roles.findByName(roleName)
                        .orElseThrow(() -> new IllegalStateException("Required account role is missing"));
                users.save(new User(role, request.email(), hash, request.displayName(), true, Instant.now()));
                return Result.CREATED;
            });
        } catch (DataIntegrityViolationException conflict) {
            // A concurrent registration may have won the unique email constraint.
            // Handle the failure only after rollback, without exposing SQL or inputs.
            return Result.UNAVAILABLE;
        }
    }
}
