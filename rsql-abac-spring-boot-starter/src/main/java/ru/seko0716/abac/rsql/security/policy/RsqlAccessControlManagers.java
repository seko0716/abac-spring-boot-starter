package ru.seko0716.abac.rsql.security.policy;

import org.springframework.security.authorization.AuthorityAuthorizationManager;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.authorization.AuthorizationManagers;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import ru.seko0716.abac.rsql.security.policy.RsqlAbacProperties.AccessControl;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;


/**
 * Builds the {@link AuthorizationManager} of one {@code access-control} item.
 * Roles ({@code PERMIT_ALL}, {@code DENY_ALL} or role names) and the RSQL policy for the {@code action} are combined
 * with {@code ALL_OF} (default) or {@code ANY_OF}.
 */
public final class RsqlAccessControlManagers {

    public static final String PERMIT_ALL = "PERMIT_ALL";
    public static final String DENY_ALL = "DENY_ALL";

    private RsqlAccessControlManagers() {
    }

    /**
     * @param rule        the access-control item
     * @param enforcement policy enforcement
     * @param resource    builds the resource for the policy check from the request; an empty map means a list query
     * @return manager for the item
     * @throws IllegalArgumentException if the item has neither roles nor action
     */
    public static AuthorizationManager<RequestAuthorizationContext> build(
        AccessControl rule, RsqlPolicyEnforcement enforcement, Function<HttpServletRequest, Object> resource
    ) {
        List<AuthorizationManager<RequestAuthorizationContext>> managers = new ArrayList<>();
        AuthorizationManager<RequestAuthorizationContext> roles = roleManager(rule.roles());
        if (roles != null) {
            managers.add(roles);
        }
        if (rule.action() != null && !rule.action().isBlank()) {
            managers.add(policyManager(rule.action(), enforcement, resource));
        }
        if (managers.isEmpty()) {
            throw new IllegalArgumentException(
                "access-control " + rule.method() + " " + rule.endpoint() + " has neither roles nor action");
        }
        @SuppressWarnings("unchecked")
        AuthorizationManager<RequestAuthorizationContext>[] array = managers.toArray(AuthorizationManager[]::new);
        return switch (rule.managerApplicationOption()) {
            case ALL_OF -> AuthorizationManagers.allOf(array);
            case ANY_OF -> AuthorizationManagers.anyOf(array);
        };
    }

    private static AuthorizationManager<RequestAuthorizationContext> roleManager(List<String> roles) {
        if (roles == null || roles.isEmpty()) {
            return null;
        }
        if (roles.contains(PERMIT_ALL)) {
            return (authentication, object) -> new AuthorizationDecision(true);
        }
        if (roles.contains(DENY_ALL)) {
            return (authentication, object) -> new AuthorizationDecision(false);
        }
        return AuthorityAuthorizationManager.hasAnyAuthority(roles.toArray(String[]::new));
    }

    private static AuthorizationManager<RequestAuthorizationContext> policyManager(
        String action, RsqlPolicyEnforcement enforcement, Function<HttpServletRequest, Object> resource
    ) {
        RsqlAbacAuthorizationManager manager = new RsqlAbacAuthorizationManager(enforcement, action, resource);
        return (authentication, context) -> new AuthorizationDecision(
            manager.isGranted(authentication.get(), context.getRequest()));
    }
}
