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

class RsqlPolicyParamsTest {

    private static final Subject ADMIN = new Subject("dana", List.of("ADMIN"));
    private static final Map<String, Object> DRAFT_NEWS = Map.of("status", "DRAFT", "category", "news");

    private final RsqlPolicyEnforcement enforcement = new RsqlPolicyEnforcement(List.of(
        new RsqlPolicyRule("admins see drafts of a category", "d",
            "subject.roles=='ADMIN';action=='READ_DRAFT'",
            "status=='DRAFT';category==${param.category}")
    ));

    private static Map<String, Object> env(String category) {
        return Map.of(RsqlPolicyEnforcement.PARAMS, Map.of("category", category));
    }

    @BeforeEach
    void setUp() {
        RsqlFilterContextHolder.clearRsqlContext();
    }

    @AfterEach
    void tearDown() {
        RsqlFilterContextHolder.clearRsqlContext();
    }

    @Test
    void singleResourceUsesQueryParam() {
        assertTrue(enforcement.check(ADMIN, DRAFT_NEWS, "READ_DRAFT", env("news")));
        assertFalse(enforcement.check(ADMIN, DRAFT_NEWS, "READ_DRAFT", env("sport")));
    }

    @Test
    void missingQueryParamDeniesAccess() {
        assertFalse(enforcement.check(ADMIN, DRAFT_NEWS, "READ_DRAFT", Map.of()));
    }

    @Test
    void listQueryPublishesSqlConditionWithParam() {
        assertTrue(enforcement.check(ADMIN, Map.of(), "READ_DRAFT", env("news")));

        List<QuerySupport> filters = RsqlFilterContextHolder.getRsqlRules();
        assertEquals(List.of("status=='DRAFT';category=='news'"),
            filters.stream().map(QuerySupport::getRsqlQuery).toList());
    }

    @Test
    void listQueryWithoutParamIsDenied() {
        assertFalse(enforcement.check(ADMIN, Map.of(), "READ_DRAFT", Map.of()));
        assertTrue(RsqlFilterContextHolder.getRsqlRules().isEmpty());
    }
}
