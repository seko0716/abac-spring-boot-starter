package ru.seko0716.abac.core.security;

import org.springframework.http.HttpMethod;
import org.springframework.security.access.expression.SecurityExpressionHandler;
import org.springframework.security.authorization.AuthorityAuthorizationManager;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationManagers;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.access.expression.WebExpressionAuthorizationManager;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;
import ru.seko0716.abac.core.security.properties.SecurityProperty;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class AccessControlConfigurer {
    public static final AuthorizationManager<RequestAuthorizationContext> permitAllAuthorizationManager =
        (a, o) -> new AuthorizationDecision(true);
    public static final AuthorizationManager<RequestAuthorizationContext> denyAllAuthorizationManager =
        (a, o) -> new AuthorizationDecision(false);
    public static final String PERMIT_ALL = "PERMIT_ALL";
    public static final String DENY_ALL = "DENY_ALL";

    @SuppressWarnings("unchecked")
    public void accessControl(
        HttpSecurity httpSecurity, SecurityProperty securityProperty,
        SecurityExpressionHandler<RequestAuthorizationContext> expressionHandler
    ) throws Exception {
        for (SecurityProperty.AccessControlProperty acProperty : securityProperty.getAccessControl()) {
            httpSecurity.authorizeHttpRequests(request -> {
                List<AuthorizationManager<RequestAuthorizationContext>> authorizationManagers = new ArrayList<>();
                if (StringUtils.hasText(acProperty.expression())) {
                    var abacManager = new WebExpressionAuthorizationManager(acProperty.expression());
                    abacManager.setExpressionHandler(expressionHandler);
                    authorizationManagers.add(abacManager);
                }
                if (!CollectionUtils.isEmpty(acProperty.roles())) {
                    if (acProperty.roles().contains(PERMIT_ALL)) {
                        authorizationManagers.add(permitAllAuthorizationManager);
                    } else if (acProperty.roles().contains(DENY_ALL)) {
                        authorizationManagers.add(denyAllAuthorizationManager);
                    } else {
                        String[] roles = acProperty.roles().toArray(String[]::new);
                        authorizationManagers.add(AuthorityAuthorizationManager.hasAnyAuthority(roles));
                    }
                }
                if (authorizationManagers.isEmpty()) {
                    throw new IllegalStateException("No authorization manager found");
                }
                var matcher = PathPatternRequestMatcher.withDefaults().matcher(
                    HttpMethod.valueOf(acProperty.method()),
                    acProperty.endpoint()
                );
                var array = authorizationManagers.toArray(AuthorizationManager[]::new);
                switch (acProperty.managerApplicationOption()) {
                    case ALL_OF -> request.requestMatchers(matcher).access(AuthorizationManagers.allOf(array));
                    case ANY_OF -> request.requestMatchers(matcher).access(AuthorizationManagers.anyOf(array));
                }
            });
        }
    }

    public void publicEndpoints(HttpSecurity httpSecurity, SecurityProperty securityProperty) throws Exception {
        List<RequestMatcher> publicRequestMatchers = securityProperty.getPublicEndpoints()
            .stream()
            .map(it -> PathPatternRequestMatcher.withDefaults().matcher(it))
            .collect(Collectors.toList());
        OrRequestMatcher publicUrls = getOrRequestMatcher(publicRequestMatchers);
        httpSecurity.authorizeHttpRequests(request -> request.requestMatchers(publicUrls).permitAll());
    }

    private OrRequestMatcher getOrRequestMatcher(List<RequestMatcher> publicRequestMathcers) {
        return new OrRequestMatcher(publicRequestMathcers);
    }
}
