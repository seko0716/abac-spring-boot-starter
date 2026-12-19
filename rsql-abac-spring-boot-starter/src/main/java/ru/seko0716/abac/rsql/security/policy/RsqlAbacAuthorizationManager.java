package ru.seko0716.abac.rsql.security.policy;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import ru.seko0716.abac.core.security.policy.Subject;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Checks one access rule ({@code access-control} item) for the current user and the current request.
 * The resource is built from the request (body, path) lazily: only when at least one rule applies to the action.
 * The query parameters of the request are passed to the policies as {@code ${param.NAME}}.
 */
public class RsqlAbacAuthorizationManager {

    private final RsqlPolicyEnforcement enforcement;
    private final String action;
    private final Function<HttpServletRequest, Object> resource;

    /**
     * @param enforcement policy enforcement
     * @param action      operation name matched against {@code action} in the policies
     * @param resource    builds the resource to check from the request; an empty {@link Map} means a list query
     */
    public RsqlAbacAuthorizationManager(
        RsqlPolicyEnforcement enforcement, String action, Function<HttpServletRequest, Object> resource
    ) {
        this.enforcement = enforcement;
        this.action = action;
        this.resource = resource;
    }

    public boolean isGranted(Authentication authentication, HttpServletRequest request) {
        Subject subject = subjectOf(authentication);
        Map<String, Object> environment = Map.of(RsqlPolicyEnforcement.PARAMS, paramsOf(request));
        if (!enforcement.hasApplicableRule(subject, action, environment)) {
            return false;
        }
        return enforcement.check(subject, resource.apply(request), action, environment);
    }

    /**
     * The first value of each query parameter.
     */
    static Map<String, String> paramsOf(HttpServletRequest request) {
        Map<String, String> params = new HashMap<>();
        request.getParameterMap().forEach((name, values) -> {
            if (values != null && values.length > 0) {
                params.put(name, values[0]);
            }
        });
        return params;
    }

    public static Subject subjectOf(Authentication authentication) {
        List<String> roles = authentication.getAuthorities().stream()
            .map(GrantedAuthority::getAuthority)
            .toList();
        return new Subject(authentication.getName(), roles);
    }
}
