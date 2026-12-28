package com.novara.security;

import com.novara.entity.User;
import org.springframework.security.core.authority.AuthorityUtils;

// Spring's principal erases credentials after authentication. Retain only the stable ID in addition.
final class AccountPrincipal extends org.springframework.security.core.userdetails.User {
    private final long accountId;

    AccountPrincipal(User user) {
        super(user.getEmail(), user.passwordHashForAuthentication(), user.isEnabled(), true, true, true,
                AuthorityUtils.createAuthorityList("ROLE_" + user.getRole().getName().name()));
        this.accountId = user.getId();
    }

    long accountId() {
        return accountId;
    }
}
