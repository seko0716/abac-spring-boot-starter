package ru.seko0716.abac.rsql.security.policy.configuration;

import org.junit.jupiter.api.Test;
import ru.seko0716.abac.rsql.security.policy.RsqlAbacProperties.AccessControl;

import static org.junit.jupiter.api.Assertions.*;

class CollectionRuleTest {

    @Test
    void getWithoutIdIsCollectionByDefault() {
        assertTrue(RsqlAbacConfiguration.isListQuery(
            new AccessControl("GET", "/api/v1/posts", null, "READ_POST", null, null)));
    }

    @Test
    void getWithIdIsNotCollection() {
        assertFalse(RsqlAbacConfiguration.isListQuery(
            new AccessControl("GET", "/api/v1/posts/{id}", null, "READ_POST", "Post", null)));
    }

    @Test
    void explicitCollectionFlagMakesPostACollection() {
        assertTrue(RsqlAbacConfiguration.isListQuery(
            new AccessControl("POST", "/api/v1/posts/search", null, "READ_POST", null, null, true)));
    }

    @Test
    void postWithoutFlagIsNotCollection() {
        assertFalse(RsqlAbacConfiguration.isListQuery(
            new AccessControl("POST", "/api/v1/posts/search", null, "READ_POST", null, null)));
    }
}
