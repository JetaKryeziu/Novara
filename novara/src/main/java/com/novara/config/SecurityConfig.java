package com.novara.config;

import com.novara.entity.Role;
import com.novara.security.CurrentAccount;
import jakarta.servlet.DispatcherType;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import java.nio.charset.StandardCharsets;

@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
public class SecurityConfig {
    @Bean
    BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12) {
            @Override
            protected boolean matchesNonNull(String raw, String encoded) {
                return raw.length() <= 72 && raw.getBytes(StandardCharsets.UTF_8).length <= 72
                        && super.matchesNonNull(raw, encoded);
            }
        };
    }

    @Bean
    SecurityFilterChain webSecurity(HttpSecurity http, CurrentAccount accounts) throws Exception {
        return http
                .authorizeHttpRequests(routes -> routes
                        // Preserve the original status without opening /error to direct requests.
                        .requestMatchers(request -> request.getDispatcherType() == DispatcherType.ERROR
                                && "/error".equals(request.getServletPath())).permitAll()
                        .requestMatchers(HttpMethod.GET, "/", "/register", "/css/**", "/js/**", "/images/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/register").permitAll()
                        .requestMatchers("/admin/**").access((auth, context) ->
                                new AuthorizationDecision(accounts.hasRole(auth.get(), Role.Name.ADMIN)))
                        .requestMatchers("/student/**", "/courses/**", "/lectures/**", "/materials/**",
                                "/stars/**", "/questions/**", "/galaxy/**", "/progress/**")
                        .access((auth, context) ->
                                new AuthorizationDecision(accounts.hasRole(auth.get(), Role.Name.STUDENT)))
                        .anyRequest().denyAll())
                .exceptionHandling(errors -> errors.accessDeniedHandler((request, response, denied) ->
                        response.setStatus(403)))
                .formLogin(form -> form
                        .failureUrl("/login?error")
                        .permitAll())
                .sessionManagement(session -> session.sessionFixation(fixation -> fixation.changeSessionId()))
                .logout(logout -> logout
                        .invalidateHttpSession(true)
                        .clearAuthentication(true)
                        .deleteCookies("JSESSIONID")
                        .permitAll())
                .build();
    }
}
