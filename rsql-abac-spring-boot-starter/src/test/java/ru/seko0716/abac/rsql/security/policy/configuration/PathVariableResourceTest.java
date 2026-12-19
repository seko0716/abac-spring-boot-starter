package ru.seko0716.abac.rsql.security.policy.configuration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.HandlerMapping;
import ru.seko0716.abac.core.security.DomainObjectResilver;
import ru.seko0716.abac.rsql.security.policy.RsqlAbacProperties;

import java.io.Serializable;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PathVariableResourceTest {

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    /**
     * Inside the security filter chain Spring MVC has not yet set the URI template attribute, so the id must be
     * taken from the endpoint pattern itself.
     */
    @Test
    void readsIdFromEndpointPatternInsideSecurityChain() {
        MockHttpServletRequest request = new MockHttpServletRequest("PUT", "/api/v1/posts/42");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        RecordingResilver resilver = new RecordingResilver();
        RsqlAbacProperties.AccessControl rule = new RsqlAbacProperties.AccessControl(
            "PUT", "/api/v1/posts/{id}", null, "UPDATE_POST", "Post", null);

        Object resource = RsqlAbacConfiguration.resolveSingle(rule, resilver, request);

        assertEquals("42", resilver.id);
        assertEquals("Post", resilver.type);
        assertEquals("loaded", resource);
    }

    @Test
    void failsWithoutPathVariable() {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        RsqlAbacProperties.AccessControl rule = new RsqlAbacProperties.AccessControl(
            "PUT", "/api/v1/posts/{id}", null, "UPDATE_POST", "Post", null);

        MockHttpServletRequest withoutId = new MockHttpServletRequest("PUT", "/api/v1/posts/");

        assertThrows(IllegalStateException.class,
            () -> RsqlAbacConfiguration.resolveSingle(rule, new RecordingResilver(), withoutId));
    }

    /**
     * Records the arguments of {@link DomainObjectResilver#resolve}; the real resilver needs entity providers.
     */
    private static final class RecordingResilver extends DomainObjectResilver {
        String id;
        String type;

        RecordingResilver() {
            super(Map.of(), Map.of());
        }

        @Override
        public Object resolve(Serializable targetId, String targetType) {
            this.id = String.valueOf(targetId);
            this.type = targetType;
            return "loaded";
        }
    }
}
