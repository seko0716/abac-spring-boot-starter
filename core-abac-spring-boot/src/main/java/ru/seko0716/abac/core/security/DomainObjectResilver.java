package ru.seko0716.abac.core.security;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.web.util.WebUtils;
import ru.seko0716.abac.core.filter.CachedBodyHttpServletRequestWrapper;
import ru.seko0716.abac.core.security.provider.EntityAbacInfoProvider;

import java.io.Serializable;
import java.util.Collections;
import java.util.Map;

@RequiredArgsConstructor
public class DomainObjectResilver {
    private final Map<PathPatternRequestMatcher, String> requestMatcher2Entity;
    private final Map<String, EntityAbacInfoProvider> entityAbacInfoProviders;

    public Object resolve(Object targetDomainObject) {
        if (targetDomainObject instanceof HttpServletRequest request) {
            return resolveByRequest(request);
        }
        return targetDomainObject;
    }

    private Object resolveByRequest(HttpServletRequest request) {
        var cachedRequest = WebUtils.getNativeRequest(request, CachedBodyHttpServletRequestWrapper.class);
        if (cachedRequest == null) {
            throw new IllegalStateException("Request is not cached");
        }
        String targetType = getTargetType(request);
        EntityAbacInfoProvider entityAbacInfoProvider = entityAbacInfoProviders.get(targetType);
        if (entityAbacInfoProvider == null) {
            throw new IllegalStateException("Unknown entity type " + targetType);
        }
        if (request.getMethod().equalsIgnoreCase("GET")) {
            return Collections.emptyMap();
        }
        return entityAbacInfoProvider.provide(cachedRequest.getInputStream());
    }

    private String getTargetType(HttpServletRequest request) {
        String servletPath = request.getServletPath();
        return requestMatcher2Entity.entrySet().stream()
            .filter(entry -> entry.getKey().matches(request))
            .findFirst().map(Map.Entry::getValue)
            .orElseThrow(() -> new IllegalStateException("Cannot resolve type by request " + servletPath));
    }

    public Object resolve(Serializable targetId, String targetType) {
        EntityAbacInfoProvider entityAbacInfoProvider = entityAbacInfoProviders.get(targetType);
        if (entityAbacInfoProvider == null) {
            throw new IllegalStateException("Unknown entity type " + targetType);
        }
        return entityAbacInfoProvider.provide(targetId);
    }
}
