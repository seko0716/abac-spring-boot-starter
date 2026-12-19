package ru.seko0716.abac.core.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;

@Slf4j
@RequiredArgsConstructor
public class CachedBodyHttpServletRequestFilter extends OncePerRequestFilter implements Ordered {
    public static final String REQUEST_MATCHER_2_ENTITY = "REQUEST_MATCHER_2_ENTITY";
    private final Map<PathPatternRequestMatcher, String> requestMatcher2Entity;

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 100;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
        throws ServletException, IOException {
        if (requestMatcher2Entity.keySet().stream().anyMatch(it -> it.matches(request))) {
            CachedBodyHttpServletRequestWrapper wrapper = new CachedBodyHttpServletRequestWrapper(request);
            filterChain.doFilter(wrapper, response);
            return;
        }
        filterChain.doFilter(request, response);
    }
}
