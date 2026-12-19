package ru.seko0716.abac.rsql.security.policy;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.BindException;
import org.springframework.boot.context.properties.bind.UnboundConfigurationPropertiesException;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import ru.seko0716.abac.rsql.security.policy.RsqlAbacProperties.AccessControl;
import ru.seko0716.abac.rsql.security.policy.RsqlAbacProperties.ManagerApplicationOption;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RsqlAbacPropertiesTest {

    @Test
    void bindsAccessControlWithoutSpelFields() {
        Map<String, String> source = Map.of(
            "spring.security.abac.access-control[0].method", "PUT",
            "spring.security.abac.access-control[0].endpoint", "/api/v1/posts/{id}",
            "spring.security.abac.access-control[0].roles", "WRITER,ADMIN",
            "spring.security.abac.access-control[0].action", "UPDATE_POST",
            "spring.security.abac.access-control[0].resource-type", "Post",
            "spring.security.abac.access-control[0].manager-application-option", "ANY_OF",
            "spring.security.abac.public-endpoints[0]", "/api/v1/posts/published",
            "spring.security.abac.policy-provider.file.path", "classpath:policy.yaml"
        );

        RsqlAbacProperties properties = new Binder(new MapConfigurationPropertySource(source))
            .bind("spring.security.abac", RsqlAbacProperties.class)
            .get();

        AccessControl rule = properties.getAccessControl().get(0);
        assertEquals("PUT", rule.method());
        assertEquals("/api/v1/posts/{id}", rule.endpoint());
        assertEquals(List.of("WRITER", "ADMIN"), rule.roles());
        assertEquals("UPDATE_POST", rule.action());
        assertEquals("Post", rule.resourceType());
        assertEquals(ManagerApplicationOption.ANY_OF, rule.managerApplicationOption());
        assertEquals(List.of("/api/v1/posts/published"), properties.getPublicEndpoints());
        assertEquals("classpath:policy.yaml", properties.getPolicyProvider().getFile().getPath());
    }

    @Test
    void defaultsToAllOf() {
        AccessControl rule = new AccessControl("GET", "/api/v1/posts", List.of(), "READ_POSTS", null, null);

        assertEquals(ManagerApplicationOption.ALL_OF, rule.managerApplicationOption());
    }

    @Test
    void rejectsExpressionField() {
        Map<String, String> source = Map.of(
            "spring.security.abac.access-control[0].method", "GET",
            "spring.security.abac.access-control[0].endpoint", "/x",
            "spring.security.abac.access-control[0].expression", "hasPermission(request, 'READ')"
        );

        BindException e = assertThrows(BindException.class,
            () -> RsqlAbacProperties.bind(List.of(new MapConfigurationPropertySource(source))));
        UnboundConfigurationPropertiesException cause =
            assertInstanceOf(UnboundConfigurationPropertiesException.class, e.getCause());
        assertTrue(cause.getMessage().contains("expression"), cause.getMessage());
    }
}
