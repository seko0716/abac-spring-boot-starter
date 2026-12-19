package ru.seko0716.abac.rsql.security.policy.configuration;

import jakarta.persistence.EntityManagerFactory;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.access.expression.DefaultHttpSecurityExpressionHandler;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import ru.seko0716.abac.core.filter.CachedBodyHttpServletRequestFilter;
import ru.seko0716.abac.core.security.AbacPermissionEvaluator;
import ru.seko0716.abac.core.security.DomainObjectResilver;
import ru.seko0716.abac.core.security.policy.RsqlQuerySupportBuilder;
import ru.seko0716.abac.core.security.provider.EntityAbacInfoProvider;
import ru.seko0716.abac.rsql.security.policy.RsqlAbacProperties;
import ru.seko0716.abac.rsql.security.policy.RsqlAccessControlConfigurer;
import ru.seko0716.abac.rsql.security.policy.RsqlPolicyEnforcement;
import ru.seko0716.abac.rsql.security.policy.RsqlPolicyProvider;
import ru.seko0716.abac.rsql.security.policy.filter.RsqlFilterContextCleanupFilter;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Auto-configuration of RSQL-based ABAC. Enabled by {@code AutoConfiguration.imports}.
 * Access rules are configured in {@code spring.security.abac.access-control}, policies in the file from
 * {@code spring.security.abac.policy-provider.file.path}.
 */
@AutoConfigureBefore(SecurityAutoConfiguration.class)
@Configuration
public class RsqlAbacConfiguration {

    /**
     * Strict binding of {@code spring.security.abac}: unknown keys (e.g. the removed {@code expression}) fail the start.
     */
    @Bean
    public RsqlAbacProperties rsqlAbacProperties(Environment environment) {
        return RsqlAbacProperties.bind(ConfigurationPropertySources.get(environment));
    }

    /**
     * Auditing ({@code @CreatedBy}, {@code @LastModifiedBy}) is enabled only when JPA is used by the application.
     */
    @Configuration
    @ConditionalOnClass(EnableJpaAuditing.class)
    @ConditionalOnBean(EntityManagerFactory.class)
    @EnableJpaAuditing
    static class JpaAuditingConfiguration {

        @Bean
        public SafeAuditorAware safeAuditorAware() {
            return new SafeAuditorAware();
        }
    }

    @Bean
    public RsqlPolicyProvider rsqlPolicyProvider(RsqlAbacProperties properties) {
        String path = properties.getPolicyProvider().getFile().getPath();
        if (path == null || path.isBlank()) {
            throw new IllegalStateException("spring.security.abac.policy-provider.file.path must be set");
        }
        return new RsqlPolicyProvider(path);
    }

    @Bean
    public RsqlPolicyEnforcement rsqlPolicyEnforcement(RsqlPolicyProvider rsqlPolicyProvider) {
        return new RsqlPolicyEnforcement(rsqlPolicyProvider.provide());
    }

    @Bean
    public DefaultHttpSecurityExpressionHandler defaultHttpSecurityExpressionHandler(
        AbacPermissionEvaluator abacPermissionEvaluator
    ) {
        DefaultHttpSecurityExpressionHandler expressionHandler = new DefaultHttpSecurityExpressionHandler();
        expressionHandler.setPermissionEvaluator(abacPermissionEvaluator);
        return expressionHandler;
    }

    @Bean
    public AbacPermissionEvaluator abacPermissionEvaluator(
        DomainObjectResilver domainObjectResilver,
        RsqlPolicyEnforcement rsqlPolicyEnforcement
    ) {
        return new AbacPermissionEvaluator(domainObjectResilver, rsqlPolicyEnforcement);
    }

    @Bean
    public Map<String, EntityAbacInfoProvider> entityAbacInfoProviders(List<EntityAbacInfoProvider> providers) {
        return providers.stream().collect(Collectors.toMap(EntityAbacInfoProvider::entity, it -> it));
    }

    @Bean
    public Map<PathPatternRequestMatcher, String> requestMatcher2Entity(RsqlAbacProperties properties) {
        return properties.getAccessControl().stream()
            .filter(it -> it.resourceType() != null)
            .collect(Collectors.toMap(
                it -> PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.valueOf(it.method()), it.endpoint()),
                RsqlAbacProperties.AccessControl::resourceType
            ));
    }

    @Bean
    public DomainObjectResilver domainObjectResilver(
        Map<PathPatternRequestMatcher, String> requestMatcher2Entity,
        Map<String, EntityAbacInfoProvider> entityAbacInfoProviders
    ) {
        return new DomainObjectResilver(requestMatcher2Entity, entityAbacInfoProviders);
    }

    @Bean
    public CachedBodyHttpServletRequestFilter cachedBodyHttpServletRequestFilter(
        Map<PathPatternRequestMatcher, String> requestMatcher2Entity
    ) {
        return new CachedBodyHttpServletRequestFilter(requestMatcher2Entity);
    }

    @Bean
    public RsqlFilterContextCleanupFilter rsqlFilterContextCleanupFilter() {
        return new RsqlFilterContextCleanupFilter();
    }

    /**
     * Builds {@code QuerySupport} and {@code SortSupport} from request parameters, for list endpoints.
     */
    @Bean
    @ConditionalOnMissingBean(RsqlQuerySupportBuilder.class)
    public RsqlQuerySupportBuilder rsqlQuerySupportBuilder() {
        return new RsqlQuerySupportBuilder();
    }

    /**
     * Stateless chain: public endpoints, then {@code access-control}; everything else is denied.
     * CSRF is disabled because the API is stateless and authenticated with bearer tokens.
     */
    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnMissingBean(SecurityFilterChain.class)
    public SecurityFilterChain rsqlAbacSecurityFilterChain(
        HttpSecurity httpSecurity,
        RsqlAccessControlConfigurer rsqlAccessControlConfigurer
    ) throws Exception {
        httpSecurity
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(manager -> manager.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        rsqlAccessControlConfigurer.publicEndpoints(httpSecurity);
        rsqlAccessControlConfigurer.accessControl(httpSecurity);
        httpSecurity.authorizeHttpRequests(request -> request.anyRequest().denyAll());
        return httpSecurity.build();
    }

    @Bean
    public RsqlAccessControlConfigurer rsqlAccessControlConfigurer(
        RsqlAbacProperties properties,
        RsqlPolicyEnforcement rsqlPolicyEnforcement,
        DomainObjectResilver domainObjectResilver
    ) {
        return new RsqlAccessControlConfigurer(properties, rsqlPolicyEnforcement, rule -> {
            if (isListQuery(rule)) {
                return request -> Map.of();
            }
            if ("POST".equalsIgnoreCase(rule.method()) && !rule.endpoint().contains("{")) {
                return request -> resolveCreate(rule, domainObjectResilver, request);
            }
            return request -> resolveSingle(rule, domainObjectResilver, request);
        });
    }

    /**
     * GET without a path variable is a list query: the policy is applied as SQL filters, not to a single object.
     */
    static boolean isListQuery(RsqlAbacProperties.AccessControl rule) {
        if (rule.collection()) {
            return true;
        }
        return "GET".equalsIgnoreCase(rule.method()) && !rule.endpoint().contains("{");
    }

    /**
     * Loads the entity addressed by the {@code {id}} path variable of the current request.
     *
     * @throws IllegalStateException if the rule has no resource type or the request has no {@code id} path variable
     */
    static Object resolveSingle(
        RsqlAbacProperties.AccessControl rule, DomainObjectResilver resilver, HttpServletRequest request
    ) {
        if (rule.resourceType() == null || rule.resourceType().isBlank()) {
            throw new IllegalStateException(
                "access-control " + rule.method() + " " + rule.endpoint() + " needs resource-type");
        }
        return resilver.resolve(pathId(rule, request), rule.resourceType());
    }

    /**
     * Creation: the entity is built from the request body, which {@code DomainObjectResilver} reads from the
     * cached body. The id is not used, because the new entity has none yet.
     *
     * @throws IllegalStateException if the rule has no resource type
     */
    static Object resolveCreate(
        RsqlAbacProperties.AccessControl rule, DomainObjectResilver resilver, HttpServletRequest request
    ) {
        if (rule.resourceType() == null || rule.resourceType().isBlank()) {
            throw new IllegalStateException(
                "access-control " + rule.method() + " " + rule.endpoint() + " needs resource-type");
        }
        return resilver.resolve(request);
    }

    /**
     * The request of the current thread. It is set by the servlet request context before the security filter chain.
     */
    private static HttpServletRequest currentRequest() {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            throw new IllegalStateException("no current request to check the access rule for");
        }
        return attributes.getRequest();
    }

    /**
     * The id is read by matching the request against the endpoint pattern. Inside the security filter chain the
     * Spring MVC URI template attribute is not set yet, so it can not be used here.
     */
    private static String pathId(RsqlAbacProperties.AccessControl rule, HttpServletRequest request) {
        PathPatternRequestMatcher matcher = PathPatternRequestMatcher.withDefaults()
            .matcher(HttpMethod.valueOf(rule.method()), rule.endpoint());
        Map<String, String> variables = matcher.matcher(request).getVariables();
        String id = variables.get("id");
        if (id == null) {
            throw new IllegalStateException("request has no {id} path variable for " + rule.endpoint());
        }
        return id;
    }
}
