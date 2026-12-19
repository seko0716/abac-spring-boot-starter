package ru.seko0716.abac.blog.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import io.jsonwebtoken.JwtException;

import java.io.IOException;
import java.util.List;

/**
 * Reads {@code Authorization: Bearer <token>} and puts the user with the roles into the security context.
 * Roles are used as they are (without the {@code ROLE_} prefix), so that policies can check {@code subject.roles}.
 * An invalid token is ignored: the request stays anonymous and is denied by the access rules.
 */
public class BearerTokenFilter extends OncePerRequestFilter {

    private final JwtService jwtService;

    public BearerTokenFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
        throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            try {
                JwtService.Authenticated user = jwtService.parse(header.substring(7));
                List<SimpleGrantedAuthority> authorities = user.roles().stream()
                    .map(SimpleGrantedAuthority::new)
                    .toList();
                SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(user.username(), null, authorities));
            } catch (JwtException | IllegalArgumentException ignored) {
                // anonymous request
            }
        }
        chain.doFilter(request, response);
    }
}
