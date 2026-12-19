package ru.seko0716.abac.rsql.security.policy;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ru.seko0716.abac.core.security.policy.Subject;
import ru.seko0716.rsql.inmemory.RSQLInMemoryFilter;

import java.util.Map;

/**
 * ABAC policy rule written in RSQL.
 * <ul>
 *     <li>{@code target} selects the rules that apply to the current subject and action. It is checked in memory
 *     against {@code {subject, action}}, e.g. {@code subject.roles=='WRITER';action=='UPDATE_POST'};</li>
 *     <li>{@code condition} describes which resources the rule allows. It is checked in memory against the resource
 *     and converted to a SQL filter for list queries. {@code ${subject.username}} is available in both fields.</li>
 * </ul>
 * An empty {@code target} or {@code condition} matches everything.
 */
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class RsqlPolicyRule {
    private String name;
    private String description;
    private String target;
    private String condition;

    /**
     * @return {@code true} if the rule applies to the subject performing the action
     */
    public boolean appliesTo(Subject subject, Object action) {
        return appliesTo(subject, action, Map.of());
    }

    public boolean appliesTo(Subject subject, Object action, Map<String, String> params) {
        return matches(target, subject, params, Map.of("subject", subject, "action", String.valueOf(action)));
    }

    /**
     * @return {@code true} if the resource satisfies the condition for the subject
     */
    public boolean allows(Subject subject, Object resource) {
        return allows(subject, resource, Map.of());
    }

    public boolean allows(Subject subject, Object resource, Map<String, String> params) {
        return matches(condition, subject, params, resource);
    }

    /**
     * @return RSQL for the database with {@code ${subject.username}} replaced; empty if there is no condition
     */
    public String rsqlFor(Subject subject) {
        return rsqlFor(subject, Map.of());
    }

    public String rsqlFor(Subject subject, Map<String, String> params) {
        String resolved = RsqlPlaceholders.resolve(condition, subject.username(), params);
        return resolved == null ? "" : resolved;
    }

    /**
     * Parses all expressions of the rule, so that broken policies fail at startup.
     *
     * @throws IllegalArgumentException if a placeholder is unknown or an expression is not valid RSQL
     */
    public void validate() {
        for (String expression : new String[]{target, condition}) {
            if (expression == null || expression.isBlank()) {
                continue;
            }
            if (expression.matches("(?s).*['\"]\\$\\{param\\.[A-Za-z0-9_.-]+}['\"].*")) {
                throw new IllegalArgumentException(
                    "invalid policy '" + name + "': query parameter placeholder must not be quoted");
            }
            try {
                RSQLInMemoryFilter.of(RsqlPlaceholders.resolve(
                    expression.replaceAll("\\$\\{param\\.[A-Za-z0-9_.-]+}", "validation"), "validation",
                    Map.of()));
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("invalid policy '" + name + "': " + e.getMessage(), e);
            }
        }
    }

    private boolean matches(String rsql, Subject subject, Map<String, String> params, Object input) {
        if (rsql == null || rsql.isBlank()) {
            return true;
        }
        return RSQLInMemoryFilter.of(RsqlPlaceholders.resolve(rsql, subject.username(), params)).test(input);
    }
}
