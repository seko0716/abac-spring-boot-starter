package ru.seko0716.abac.core.security.policy;


public interface PolicyEnforcement {
    boolean check(Subject subject, Object resource, Object action, Object environment);
}
