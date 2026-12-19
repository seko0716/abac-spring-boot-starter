package ru.seko0716.abac.core.security.policy;

public interface PolicyRule {
    Boolean checkTarget(SecurityAccessContext ctx);

    Boolean checkCondition(SecurityAccessContext ctx);

    String getRsqlCondition();
}
