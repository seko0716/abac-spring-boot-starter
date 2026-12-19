package ru.seko0716.abac.rsql.security.policy;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import ru.seko0716.abac.core.security.RsqlFilterContextHolder;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RsqlRequestAuthorizationTest {

    private static final Authentication DANA = new UsernamePasswordAuthenticationToken(
        "dana", null, List.of(new SimpleGrantedAuthority("ADMIN")));

    private final RsqlPolicyEnforcement enforcement = new RsqlPolicyEnforcement(List.of(
        new RsqlPolicyRule("admins see drafts of a category", "d",
            "subject.roles=='ADMIN';action=='READ_DRAFT'", "status=='DRAFT';category==${param.category}")
    ));

    @Test
    void queryParamFromRequestReachesThePolicy() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/drafts");
        request.setParameter("category", "news");
        RsqlAbacAuthorizationManager manager = new RsqlAbacAuthorizationManager(
            enforcement, "READ_DRAFT", req -> Map.of("status", "DRAFT", "category", "news"));

        assertTrue(manager.isGranted(DANA, request));
    }

    @Test
    void requestWithoutParamIsDenied() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/drafts");
        RsqlAbacAuthorizationManager manager = new RsqlAbacAuthorizationManager(
            enforcement, "READ_DRAFT", req -> Map.of("status", "DRAFT", "category", "news"));

        assertFalse(manager.isGranted(DANA, request));
    }

    @Test
    void listQueryPublishesFiltersWithRequestParam() {
        RsqlFilterContextHolder.clearRsqlContext();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/drafts");
        request.setParameter("category", "news");
        RsqlAbacAuthorizationManager manager = new RsqlAbacAuthorizationManager(
            enforcement, "READ_DRAFT", req -> Map.of());

        assertTrue(manager.isGranted(DANA, request));
        assertEquals(1, RsqlFilterContextHolder.getRsqlRules().size());
        RsqlFilterContextHolder.clearRsqlContext();
    }
}
