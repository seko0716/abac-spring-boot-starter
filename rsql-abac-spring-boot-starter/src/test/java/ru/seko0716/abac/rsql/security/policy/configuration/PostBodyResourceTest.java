package ru.seko0716.abac.rsql.security.policy.configuration;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import ru.seko0716.abac.core.security.DomainObjectResilver;
import ru.seko0716.abac.rsql.security.policy.RsqlAbacProperties;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PostBodyResourceTest {

    @Test
    void createRuleWithResourceTypeChecksRequestBody() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/posts");
        RsqlAbacProperties.AccessControl rule = new RsqlAbacProperties.AccessControl(
            "POST", "/api/v1/posts", null, "CREATE_POST", "Post", null);
        RecordingResilver resilver = new RecordingResilver();

        Object resource = RsqlAbacConfiguration.resolveCreate(rule, resilver, request);

        assertSame(request, resilver.requestArgument);
        assertEquals("loaded", resource);
    }

    @Test
    void createRuleWithoutResourceTypeIsRejected() {
        RsqlAbacProperties.AccessControl rule = new RsqlAbacProperties.AccessControl(
            "POST", "/api/v1/posts", null, "CREATE_POST", null, null);

        assertThrows(IllegalStateException.class, () -> RsqlAbacConfiguration.resolveCreate(
            rule, new RecordingResilver(), new MockHttpServletRequest("POST", "/api/v1/posts")));
    }

    private static final class RecordingResilver extends DomainObjectResilver {
        Object requestArgument;

        RecordingResilver() {
            super(Map.of(), Map.of());
        }

        @Override
        public Object resolve(Object targetDomainObject) {
            this.requestArgument = targetDomainObject;
            return "loaded";
        }
    }
}
