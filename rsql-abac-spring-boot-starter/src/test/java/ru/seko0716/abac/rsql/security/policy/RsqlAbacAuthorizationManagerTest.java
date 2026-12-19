package ru.seko0716.abac.rsql.security.policy;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import ru.seko0716.abac.core.security.RsqlFilterContextHolder;
import ru.seko0716.abac.core.security.policy.Subject;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RsqlAbacAuthorizationManagerTest {

    private static final Authentication ALICE = new UsernamePasswordAuthenticationToken(
        "alice", null, List.of(new SimpleGrantedAuthority("WRITER")));

    private final RsqlPolicyEnforcement enforcement = new RsqlPolicyEnforcement(List.of(
        new RsqlPolicyRule("authors update own", "d", "subject.roles=='WRITER';action=='UPDATE_POST'",
            "createdBy==${subject.username}")
    ));

    @Test
    void grantsWhenPolicyAllowsResource() {
        RsqlAbacAuthorizationManager manager = new RsqlAbacAuthorizationManager(
            enforcement, "UPDATE_POST", req -> Map.of("createdBy", "alice"));

        assertTrue(manager.isGranted(ALICE, new org.springframework.mock.web.MockHttpServletRequest()));
    }

    @Test
    void deniesWhenPolicyDoesNotAllowResource() {
        RsqlAbacAuthorizationManager manager = new RsqlAbacAuthorizationManager(
            enforcement, "UPDATE_POST", req -> Map.of("createdBy", "bob"));

        assertFalse(manager.isGranted(ALICE, new org.springframework.mock.web.MockHttpServletRequest()));
    }

    @Test
    void deniesActionWithoutPolicy() {
        RsqlAbacAuthorizationManager manager = new RsqlAbacAuthorizationManager(
            enforcement, "DELETE_POST", req -> Map.of("createdBy", "alice"));

        assertFalse(manager.isGranted(ALICE, new org.springframework.mock.web.MockHttpServletRequest()));
    }

    @Test
    void resourceIsLoadedOnlyWhenNeeded() {
        RsqlAbacAuthorizationManager manager = new RsqlAbacAuthorizationManager(
            enforcement, "DELETE_POST", req -> {
                throw new AssertionError("must not load resource without matching rule");
            });

        assertFalse(manager.isGranted(ALICE, new org.springframework.mock.web.MockHttpServletRequest()));
    }

    @Test
    void listActionPublishesFiltersForDatabase() {
        RsqlFilterContextHolder.clearRsqlContext();
        RsqlAbacAuthorizationManager manager = new RsqlAbacAuthorizationManager(
            enforcement, "UPDATE_POST", req -> Map.of());

        assertTrue(manager.isGranted(ALICE, new org.springframework.mock.web.MockHttpServletRequest()));
        assertEquals(1, RsqlFilterContextHolder.getRsqlRules().size());
        RsqlFilterContextHolder.clearRsqlContext();
    }

    @Test
    void subjectIsBuiltFromAuthentication() {
        Subject subject = RsqlAbacAuthorizationManager.subjectOf(ALICE);

        assertEquals("alice", subject.username());
        assertEquals(List.of("WRITER"), subject.roles());
    }
}
