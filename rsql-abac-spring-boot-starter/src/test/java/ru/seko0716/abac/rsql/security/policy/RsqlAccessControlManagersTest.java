package ru.seko0716.abac.rsql.security.policy;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import ru.seko0716.abac.rsql.security.policy.RsqlAbacProperties.AccessControl;
import ru.seko0716.abac.rsql.security.policy.RsqlAbacProperties.ManagerApplicationOption;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

import static org.junit.jupiter.api.Assertions.*;

class RsqlAccessControlManagersTest {

    private static final Authentication ALICE = new UsernamePasswordAuthenticationToken(
        "alice", null, List.of(new SimpleGrantedAuthority("WRITER")));
    private static final Authentication BOB = new UsernamePasswordAuthenticationToken(
        "bob", null, List.of(new SimpleGrantedAuthority("READER")));

    private final RsqlPolicyEnforcement enforcement = new RsqlPolicyEnforcement(List.of(
        new RsqlPolicyRule("authors update own", "d", "subject.roles=='WRITER';action=='UPDATE_POST'",
            "createdBy==${subject.username}")
    ));

    private static AccessControl rule(List<String> roles, String action, ManagerApplicationOption option) {
        return new AccessControl("PUT", "/api/v1/posts/{id}", roles, action, "Post", option);
    }

    private static boolean granted(AuthorizationManager<RequestAuthorizationContext> manager, Authentication who) {
        return manager.authorize(() -> who, new RequestAuthorizationContext(new org.springframework.mock.web.MockHttpServletRequest())).isGranted();
    }

    @Test
    void rolesOnlyAllowsListedRole() {
        AuthorizationManager<RequestAuthorizationContext> manager = RsqlAccessControlManagers.build(
            rule(List.of("WRITER"), null, null), enforcement, req -> Map.of());

        assertTrue(granted(manager, ALICE));
        assertFalse(granted(manager, BOB));
    }

    @Test
    void permitAllAllowsEveryone() {
        AuthorizationManager<RequestAuthorizationContext> manager = RsqlAccessControlManagers.build(
            rule(List.of("PERMIT_ALL"), null, null), enforcement, req -> Map.of());

        assertTrue(granted(manager, BOB));
    }

    @Test
    void denyAllDeniesEveryone() {
        AuthorizationManager<RequestAuthorizationContext> manager = RsqlAccessControlManagers.build(
            rule(List.of("DENY_ALL"), null, null), enforcement, req -> Map.of());

        assertFalse(granted(manager, ALICE));
    }

    @Test
    void policyOnlyChecksResourceOfAction() {
        Function<HttpServletRequest, Object> resource = req -> Map.of("createdBy", "alice");
        AuthorizationManager<RequestAuthorizationContext> manager = RsqlAccessControlManagers.build(
            rule(List.of(), "UPDATE_POST", null), enforcement, resource);

        assertTrue(granted(manager, ALICE));
    }

    @Test
    void allOfRequiresRoleAndPolicy() {
        Function<HttpServletRequest, Object> resource = req -> Map.of("createdBy", "alice");
        AuthorizationManager<RequestAuthorizationContext> manager = RsqlAccessControlManagers.build(
            rule(List.of("READER"), "UPDATE_POST", ManagerApplicationOption.ALL_OF), enforcement, resource);

        assertFalse(granted(manager, ALICE));
        assertFalse(granted(manager, BOB));
    }

    @Test
    void anyOfAcceptsRoleOrPolicy() {
        Function<HttpServletRequest, Object> resource = req -> Map.of("createdBy", "bob");
        AuthorizationManager<RequestAuthorizationContext> manager = RsqlAccessControlManagers.build(
            rule(List.of("WRITER"), "UPDATE_POST", ManagerApplicationOption.ANY_OF), enforcement, resource);

        assertTrue(granted(manager, ALICE));
        assertFalse(granted(manager, BOB));
    }

    @Test
    void ruleWithoutRolesOrActionIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> RsqlAccessControlManagers.build(
            rule(List.of(), null, null), enforcement, req -> Map.of()));
    }
}
