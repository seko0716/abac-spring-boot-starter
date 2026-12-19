package ru.seko0716.abac.rsql.security.policy;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import ru.seko0716.abac.core.security.policy.Subject;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RsqlPolicyRuleTest {

    private static final Subject ALICE = new Subject("alice", List.of("WRITER", "READER"));
    private static final Subject BOB = new Subject("bob", List.of("READER"));

    @Nested
    class Target {

        @Test
        void matchesWhenRoleAndActionMatch() {
            RsqlPolicyRule rule = new RsqlPolicyRule("n", "d", "subject.roles=='WRITER';action=='CREATE_POST'", null);

            assertTrue(rule.appliesTo(ALICE, "CREATE_POST"));
            assertFalse(rule.appliesTo(BOB, "CREATE_POST"));
            assertFalse(rule.appliesTo(ALICE, "DELETE_POST"));
        }

        @Test
        void emptyTargetAppliesToEverything() {
            RsqlPolicyRule rule = new RsqlPolicyRule("n", "d", null, null);

            assertTrue(rule.appliesTo(BOB, "ANY"));
        }

        @Test
        void targetCanUseUsernamePlaceholder() {
            RsqlPolicyRule rule = new RsqlPolicyRule("n", "d", "subject.username==${subject.username}", null);

            assertTrue(rule.appliesTo(ALICE, "X"));
        }
    }

    @Nested
    class Condition {

        private final Map<String, Object> publishedPost = Map.of("status", "PUBLISHED", "createdBy", "alice");

        @Test
        void allowsResourceMatchingCondition() {
            RsqlPolicyRule rule = new RsqlPolicyRule("n", "d", null, "status=='PUBLISHED'");

            assertTrue(rule.allows(BOB, publishedPost));
            assertFalse(rule.allows(BOB, Map.of("status", "DRAFT")));
        }

        @Test
        void emptyConditionAllowsEverything() {
            RsqlPolicyRule rule = new RsqlPolicyRule("n", "d", null, "");

            assertTrue(rule.allows(BOB, Map.of()));
        }

        @Test
        void conditionUsesCurrentUsername() {
            RsqlPolicyRule rule = new RsqlPolicyRule("n", "d", null, "createdBy==${subject.username}");

            assertTrue(rule.allows(ALICE, publishedPost));
            assertFalse(rule.allows(BOB, publishedPost));
        }

        @Test
        void missingPropertyDoesNotMatch() {
            RsqlPolicyRule rule = new RsqlPolicyRule("n", "d", null, "status=='PUBLISHED'");

            assertFalse(rule.allows(BOB, Map.of("title", "no status")));
        }
    }

    @Nested
    class SqlCondition {

        @Test
        void returnsResolvedConditionForDatabase() {
            RsqlPolicyRule rule = new RsqlPolicyRule("n", "d", null, "createdBy==${subject.username};status!=DRAFT");

            assertEquals("createdBy=='alice';status!=DRAFT", rule.rsqlFor(ALICE));
        }

        @Test
        void emptyConditionBecomesEmptyRsql() {
            assertEquals("", new RsqlPolicyRule("n", "d", null, null).rsqlFor(ALICE));
        }
    }

    @Nested
    class Validation {

        @Test
        void acceptsValidRules() {
            assertDoesNotThrow(() -> new RsqlPolicyRule("n", "d", "subject.roles=='A'", "id==1").validate());
        }

        @Test
        void rejectsInvalidTargetSyntax() {
            RsqlPolicyRule rule = new RsqlPolicyRule("n", "d", "subject.roles==(", null);

            assertThrows(IllegalArgumentException.class, rule::validate);
        }

        @Test
        void rejectsInvalidConditionSyntax() {
            RsqlPolicyRule rule = new RsqlPolicyRule("n", "d", null, "status=='A");

            assertThrows(IllegalArgumentException.class, rule::validate);
        }

        @Test
        void rejectsUnknownPlaceholder() {
            RsqlPolicyRule rule = new RsqlPolicyRule("n", "d", null, "createdBy==${subject.password}");

            assertThrows(IllegalArgumentException.class, rule::validate);
        }
    }
}
