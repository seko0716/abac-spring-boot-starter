package ru.seko0716.abac.rsql.security.policy;

import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import ru.seko0716.abac.rsql.security.policy.RsqlAbacProperties.AccessControl;

import java.util.List;
import java.util.function.Function;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Applies {@code spring.security.abac.public-endpoints} and {@code spring.security.abac.access-control} to
 * {@link HttpSecurity}.
 */
public class RsqlAccessControlConfigurer {

    private final RsqlAbacProperties properties;
    private final RsqlPolicyEnforcement enforcement;
    private final ResourceProvider resourceProvider;

    /**
     * Provides the resource of an {@code access-control} item for the policy check.
     */
    @FunctionalInterface
    public interface ResourceProvider {
        /**
         * @param rule the access-control item
         * @return supplier of the resource; an empty map for a list query (GET without a path variable)
         */
        Function<HttpServletRequest, Object> resourceFor(AccessControl rule);
    }

    public RsqlAccessControlConfigurer(
        RsqlAbacProperties properties, RsqlPolicyEnforcement enforcement, ResourceProvider resourceProvider
    ) {
        this.properties = properties;
        this.enforcement = enforcement;
        this.resourceProvider = resourceProvider;
    }

    public void publicEndpoints(HttpSecurity httpSecurity) throws Exception {
        List<String> endpoints = properties.getPublicEndpoints();
        if (endpoints == null || endpoints.isEmpty()) {
            return;
        }
        httpSecurity.authorizeHttpRequests(request -> {
            for (String endpoint : endpoints) {
                request.requestMatchers(PathPatternRequestMatcher.withDefaults().matcher(endpoint)).permitAll();
            }
        });
    }

    public void accessControl(HttpSecurity httpSecurity) throws Exception {
        for (AccessControl rule : properties.getAccessControl()) {
            AuthorizationManager<RequestAuthorizationContext> manager =
                RsqlAccessControlManagers.build(rule, enforcement, resourceProvider.resourceFor(rule));
            PathPatternRequestMatcher matcher = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.valueOf(rule.method()), rule.endpoint());
            httpSecurity.authorizeHttpRequests(request -> request.requestMatchers(matcher).access(manager));
        }
    }
}
