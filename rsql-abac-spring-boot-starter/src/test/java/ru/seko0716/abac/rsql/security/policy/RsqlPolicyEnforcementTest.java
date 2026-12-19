package ru.seko0716.abac.rsql.security.policy;

import io.github.perplexhub.rsql.QuerySupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.seko0716.abac.core.security.RsqlFilterContextHolder;
import ru.seko0716.abac.core.security.policy.Subject;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RsqlPolicyEnforcementTest {

    private static final Subject ALICE = new Subject("alice", List.of("WRITER"));
    private static final Subject BOB = new Subject("bob", List.of("READER"));
    private static final Map<String, Object> ALICE_DRAFT = Map.of("status", "DRAFT", "createdBy", "alice");
    private static final Map<String, Object> PUBLISHED = Map.of("status", "PUBLISHED", "createdBy", "alice");

    private final RsqlPolicyEnforcement enforcement = new RsqlPolicyEnforcement(List.of(
        new RsqlPolicyRule("readers read published", "d", "subject.roles=='READER'", "status=='PUBLISHED'"),
        new RsqlPolicyRule("authors read own", "d", "subject.roles=='WRITER'", "createdBy==${subject.username}"),
        new RsqlPolicyRule("writers read published", "d", "subject.roles=='WRITER'", "status=='PUBLISHED'")
    ));

    @BeforeEach
    void setUp() {
        RsqlFilterContextHolder.clearRsqlContext();
    }

    @AfterEach
    void tearDown() {
        RsqlFilterContextHolder.clearRsqlContext();
    }

    @Test
    void readerSeesOnlyPublished() {
        assertTrue(enforcement.check(BOB, PUBLISHED, "GET_POST", Map.of()));
        assertFalse(enforcement.check(BOB, ALICE_DRAFT, "GET_POST", Map.of()));
    }

    @Test
    void authorSeesOwnDraft() {
        assertTrue(enforcement.check(ALICE, ALICE_DRAFT, "GET_POST", Map.of()));
    }

    @Test
    void userWithoutMatchingTargetIsDenied() {
        assertFalse(enforcement.check(new Subject("eve", List.of()), PUBLISHED, "GET_POST", Map.of()));
    }

    @Test
    void usernamePlaceholderUsesCurrentSubject() {
        Map<String, Object> bobsDraft = Map.of("status", "DRAFT", "createdBy", "bob");

        assertFalse(enforcement.check(ALICE, bobsDraft, "GET_POST", Map.of()));
    }

    @Test
    void ruleErrorIsTreatedAsNoMatch() {
        RsqlPolicyEnforcement broken = new RsqlPolicyEnforcement(List.of(
            new RsqlPolicyRule("broken", "d", null, "missing.deep.path==1")
        ));

        assertFalse(broken.check(ALICE, Map.of("status", "DRAFT"), "GET_POST", Map.of()));
    }

    @Test
    void listQueryStoresConditionsOfMatchedRulesForDatabase() {
        assertTrue(enforcement.check(ALICE, Map.of(), "GET_POSTS", Map.of()));

        List<String> filters = RsqlFilterContextHolder.getRsqlRules().stream()
            .map(QuerySupport::getRsqlQuery)
            .toList();
        assertEquals(List.of("createdBy=='alice'", "status=='PUBLISHED'"), filters);
    }

    @Test
    void listQueryWithoutMatchingRulesDeniesAccessAndPublishesNoFilters() {
        assertFalse(enforcement.check(new Subject("eve", List.of()), Map.of(), "GET_POSTS", Map.of()));
        assertTrue(RsqlFilterContextHolder.getRsqlRules().isEmpty());
    }

    @Test
    void singleResourceDoesNotPublishListFilters() {
        enforcement.check(BOB, PUBLISHED, "GET_POST", Map.of());

        assertTrue(RsqlFilterContextHolder.getRsqlRules().isEmpty());
    }
}
