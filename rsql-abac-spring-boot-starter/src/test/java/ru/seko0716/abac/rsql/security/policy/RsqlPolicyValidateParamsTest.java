package ru.seko0716.abac.rsql.security.policy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RsqlPolicyValidateParamsTest {

    @Test
    void validateAcceptsQueryParamPlaceholderWithoutAValue() {
        RsqlPolicyRule rule = new RsqlPolicyRule("by category", null, null,
            "status=='DRAFT';category==${param.category}");

        assertDoesNotThrow(rule::validate);
    }

    @Test
    void validateRejectsBrokenSyntaxAroundParamPlaceholder() {
        RsqlPolicyRule rule = new RsqlPolicyRule("broken", null, null,
            "category==${param.category}==(");

        assertThrows(IllegalArgumentException.class, rule::validate);
    }

    @Test
    void validateRejectsQuotedParamPlaceholder() {
        RsqlPolicyRule rule = new RsqlPolicyRule("quoted", null, null,
            "category=='${param.category}'");

        assertThrows(IllegalArgumentException.class, rule::validate);
    }
}
