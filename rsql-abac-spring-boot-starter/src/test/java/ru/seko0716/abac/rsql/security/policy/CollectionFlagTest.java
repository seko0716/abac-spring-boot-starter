package ru.seko0716.abac.rsql.security.policy;

import org.junit.jupiter.api.Test;
import ru.seko0716.abac.rsql.security.policy.RsqlAbacProperties.AccessControl;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CollectionFlagTest {

    @Test
    void collectionFlagDefaultsToFalse() {
        AccessControl rule = new AccessControl("GET", "/api/v1/posts/{id}", null, "READ_POST", "Post", null);

        assertFalse(rule.collection());
    }

    @Test
    void collectionFlagIsBound() {
        RsqlAbacProperties properties = RsqlAbacProperties.bind(List.of(
            new org.springframework.boot.context.properties.source.MapConfigurationPropertySource(
                java.util.Map.of(
                    "spring.security.abac.access-control[0].method", "POST",
                    "spring.security.abac.access-control[0].endpoint", "/api/v1/posts/search",
                    "spring.security.abac.access-control[0].roles", "READER",
                    "spring.security.abac.access-control[0].action", "READ_POST",
                    "spring.security.abac.access-control[0].collection", "true"))));

        assertTrue(properties.getAccessControl().get(0).collection());
    }
}
