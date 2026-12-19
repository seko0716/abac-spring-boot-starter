package ru.seko0716.abac.rsql.security.policy.configuration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class SafeAuditorAwareTest {

    private final SafeAuditorAware auditor = new SafeAuditorAware();

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void returnsAuthenticatedUsername() {
        SecurityContextHolder.getContext()
            .setAuthentication(new UsernamePasswordAuthenticationToken("alice", null, java.util.List.of()));

        assertEquals(Optional.of("alice"), auditor.getCurrentAuditor());
    }

    @Test
    void returnsEmptyWithoutAuthentication() {
        SecurityContextHolder.clearContext();

        assertFalse(auditor.getCurrentAuditor().isPresent());
    }
}
