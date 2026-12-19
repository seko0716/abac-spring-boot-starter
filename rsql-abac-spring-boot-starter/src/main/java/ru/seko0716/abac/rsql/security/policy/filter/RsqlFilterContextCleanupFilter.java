package ru.seko0716.abac.rsql.security.policy.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.web.filter.OncePerRequestFilter;
import ru.seko0716.abac.core.security.RsqlFilterContextHolder;

import java.io.IOException;

/**
 * Clears the RSQL filters of the current request from the thread-local holder after the request.
 * Without it, the filters of one request could be applied to the next request handled by the same thread.
 */
public class RsqlFilterContextCleanupFilter extends OncePerRequestFilter implements Ordered {

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
        throws ServletException, IOException {
        try {
            chain.doFilter(request, response);
        } finally {
            RsqlFilterContextHolder.clearRsqlContext();
        }
    }
}
