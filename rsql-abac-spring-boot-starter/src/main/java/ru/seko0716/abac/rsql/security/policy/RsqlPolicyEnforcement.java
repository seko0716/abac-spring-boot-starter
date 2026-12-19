package ru.seko0716.abac.rsql.security.policy;

import io.github.perplexhub.rsql.QuerySupport;
import lombok.extern.slf4j.Slf4j;
import ru.seko0716.abac.core.security.RsqlFilterContextHolder;
import ru.seko0716.abac.core.security.policy.PolicyEnforcement;
import ru.seko0716.abac.core.security.policy.Subject;

import java.util.List;
import java.util.Map;

/**
 * Decides access by RSQL policies.
 * <ul>
 *     <li>A single resource is allowed if the {@code condition} of at least one applicable rule matches it.</li>
 *     <li>A list query ({@code resource} is an empty {@link Map}, as {@code DomainObjectResilver} gives for GET) is
 *     allowed if at least one applicable rule exists. The conditions of all applicable rules are stored in
 *     {@link RsqlFilterContextHolder}; the repository adds them to the SQL query joined with OR.</li>
 * </ul>
 * An error while evaluating a rule is treated as "no match". Access is denied by default.
 */
@Slf4j
public class RsqlPolicyEnforcement implements PolicyEnforcement {

    /** Escape character for LIKE patterns, the same as in the core module. */
    public static final char LIKE_ESCAPE = '$';

    private final List<RsqlPolicyRule> rules;

    /** Key of the query parameters in the environment passed to {@link #check}. */
    public static final String PARAMS = "params";

    public RsqlPolicyEnforcement(List<RsqlPolicyRule> rules) {
        this.rules = List.copyOf(rules);
    }

    @Override
    public boolean check(Subject subject, Object resource, Object action, Object environment) {
        Map<String, String> params = paramsOf(environment);
        List<RsqlPolicyRule> applicable = applicableRules(subject, action, params);
        if (isList(resource)) {
            return checkList(subject, applicable, params);
        }
        RsqlFilterContextHolder.clearRsqlContext();
        return applicable.stream().anyMatch(rule -> safely(() -> rule.allows(subject, resource, params)));
    }

    /**
     * The environment carries the query parameters of the request under the key {@link #PARAMS}.
     */
    @SuppressWarnings("unchecked")
    private static Map<String, String> paramsOf(Object environment) {
        if (environment instanceof Map<?, ?> map && map.get(PARAMS) instanceof Map<?, ?> params) {
            return (Map<String, String>) params;
        }
        return Map.of();
    }

    /**
     * @return {@code true} if at least one rule applies to the subject and action; used to avoid loading the
     * resource when no rule can grant access
     */
    public boolean hasApplicableRule(Subject subject, Object action, Object environment) {
        return !applicableRules(subject, action, paramsOf(environment)).isEmpty();
    }

    private List<RsqlPolicyRule> applicableRules(Subject subject, Object action, Map<String, String> params) {
        return rules.stream()
            .filter(rule -> safely(() -> rule.appliesTo(subject, action, params)))
            .toList();
    }

    /**
     * Access is granted only by rules whose SQL condition can be built: a rule that needs a missing query parameter
     * gives no access and no filter (fail-closed). If no rule can be built, the list is denied.
     */
    private boolean checkList(Subject subject, List<RsqlPolicyRule> applicable, Map<String, String> params) {
        List<RsqlPolicyRule> buildable = applicable.stream()
            .filter(rule -> !paramMissing(rule, subject, params))
            .toList();
        List<QuerySupport> filters = buildable.stream()
            .map(rule -> toQuerySupport(rule, subject, params))
            .toList();
        RsqlFilterContextHolder.setRsqlContext(filters);
        return !buildable.isEmpty();
    }

    /**
     * A list rule whose query parameter is missing does not apply: its condition can not be built.
     */
    private static boolean paramMissing(RsqlPolicyRule rule, Subject subject, Map<String, String> params) {
        try {
            rule.rsqlFor(subject, params);
            return false;
        } catch (IllegalArgumentException e) {
            return true;
        }
    }

    private QuerySupport toQuerySupport(RsqlPolicyRule rule, Subject subject, Map<String, String> params) {
        return QuerySupport.builder()
            .rsqlQuery(rule.rsqlFor(subject, params))
            .likeEscapeCharacter(LIKE_ESCAPE)
            .propertyPathMapper(Map.of())
            .build();
    }

    private static boolean isList(Object resource) {
        return resource instanceof Map<?, ?> map && map.isEmpty();
    }

    private static boolean safely(RuleCheck check) {
        try {
            return check.run();
        } catch (RuntimeException e) {
            log.info("an error occurred while evaluating the rsql policy rule, treated as no match", e);
            return false;
        }
    }

    @FunctionalInterface
    private interface RuleCheck {
        boolean run();
    }
}
