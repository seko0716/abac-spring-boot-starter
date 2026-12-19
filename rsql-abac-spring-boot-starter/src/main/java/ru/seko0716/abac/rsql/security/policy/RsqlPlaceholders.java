package ru.seko0716.abac.rsql.security.policy;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Substitutes variables into RSQL policy expressions.
 * <p>
 * Supported variable: {@code ${subject.username}}. It is replaced with a quoted RSQL literal, so the value can not
 * add new comparisons to the expression. The variable must be used as a whole value, e.g. {@code createdBy==${subject.username}}.
 */
public final class RsqlPlaceholders {

    public static final String SUBJECT_USERNAME = "${subject.username}";
    private static final Pattern ANY_PLACEHOLDER = Pattern.compile("\\$\\{[^}]*}");
    private static final Pattern QUOTED_PLACEHOLDER = Pattern.compile("['\"]\\$\\{subject\\.username}['\"]");
    private static final Pattern PARAM_PLACEHOLDER = Pattern.compile("\\$\\{param\\.([A-Za-z0-9_.-]+)}");
    private static final Pattern QUOTED_PARAM_PLACEHOLDER =
        Pattern.compile("['\"]\\$\\{param\\.[A-Za-z0-9_.-]+}['\"]");

    private RsqlPlaceholders() {
    }

    /**
     * @param rsql     RSQL template; {@code null} is returned as is
     * @param username name of the current user
     * @return RSQL with variables replaced
     * @throws IllegalArgumentException if the template uses an unknown variable or a quoted variable, or the username
     *                                  is missing or contains RSQL wildcards
     */
    public static String resolve(String rsql, String username) {
        return resolve(rsql, username, Map.of());
    }

    /**
     * @param params query parameters of the request, used by {@code ${param.NAME}}
     * @throws IllegalArgumentException also if a referenced parameter is missing or contains RSQL wildcards
     */
    public static String resolve(String rsql, String username, Map<String, String> params) {
        if (rsql == null || !rsql.contains("${")) {
            return rsql;
        }
        if (QUOTED_PLACEHOLDER.matcher(rsql).find() || QUOTED_PARAM_PLACEHOLDER.matcher(rsql).find()) {
            throw new IllegalArgumentException("placeholder must not be quoted: " + rsql);
        }
        String resolved = rsql;
        if (resolved.contains(SUBJECT_USERNAME)) {
            resolved = resolved.replace(SUBJECT_USERNAME, quote(validateUsername(username)));
        }
        Matcher param = PARAM_PLACEHOLDER.matcher(resolved);
        StringBuilder out = new StringBuilder();
        while (param.find()) {
            String name = param.group(1);
            String value = params == null ? null : params.get(name);
            if (value == null) {
                throw new IllegalArgumentException("query parameter '" + name + "' is required by the policy");
            }
            param.appendReplacement(out, Matcher.quoteReplacement(quote(validateParam(name, value))));
        }
        param.appendTail(out);
        resolved = out.toString();
        Matcher unknown = ANY_PLACEHOLDER.matcher(resolved);
        if (unknown.find()) {
            throw new IllegalArgumentException("unknown placeholder " + unknown.group() + " in: " + rsql);
        }
        return resolved;
    }

    private static String validateParam(String name, String value) {
        if (value.indexOf('*') >= 0 || value.indexOf('^') >= 0) {
            throw new IllegalArgumentException("query parameter '" + name + "' must not contain RSQL wildcards");
        }
        return value;
    }

    private static String validateUsername(String username) {
        if (username == null || username.isEmpty()) {
            throw new IllegalArgumentException("username is required for ${subject.username}");
        }
        if (username.indexOf('*') >= 0 || username.indexOf('^') >= 0) {
            throw new IllegalArgumentException("username must not contain RSQL wildcards: " + username);
        }
        return username;
    }

    private static String quote(String value) {
        String escaped = value.replace("\\", "\\\\").replace("'", "\\'");
        return "'" + escaped + "'";
    }
}
