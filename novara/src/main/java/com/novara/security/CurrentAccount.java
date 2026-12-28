package com.novara.security;

import com.novara.entity.Role;
import com.novara.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class CurrentAccount {
    private final UserRepository users;

    public CurrentAccount(UserRepository users) {
        this.users = users;
    }

    public record Identity(long id, Role.Name role) {}

    public boolean hasRole(Authentication authentication, Role.Name required) {
        return resolve(authentication).filter(identity -> identity.role() == required).isPresent();
    }

    public Identity require(Role.Name required) {
        return resolve(SecurityContextHolder.getContext().getAuthentication())
                .filter(identity -> identity.role() == required)
                .orElseThrow(() -> new AccessDeniedException("Access denied"));
    }

    private Optional<Identity> resolve(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof AccountPrincipal principal)) {
            return Optional.empty();
        }
        return users.findEnabledRole(principal.accountId(), principal.getUsername())
                .filter(role -> authentication.getAuthorities().stream()
                        .anyMatch(authority -> ("ROLE_" + role.name()).equals(authority.getAuthority())))
                .map(role -> new Identity(principal.accountId(), role));
    }
}
