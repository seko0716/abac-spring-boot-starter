package ru.seko0716.abac.core.security;

import ru.seko0716.abac.core.security.policy.PolicyRule;

import java.util.List;

public interface PolicyProvider {
    List<PolicyRule> provide();
}
