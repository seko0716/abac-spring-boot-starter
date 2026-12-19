package ru.seko0716.abac.blog.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import ru.seko0716.abac.blog.security.BearerTokenFilter;
import ru.seko0716.abac.blog.security.JwtService;
import ru.seko0716.abac.rsql.security.policy.RsqlAccessControlConfigurer;

/**
 * The blog's chain: the bearer token is read first; then the public endpoints and the access rules of
 * {@code spring.security.abac.access-control}; everything else is denied.
 */
@Configuration
public class SecurityConfiguration {

    @Bean
    public SecurityFilterChain blogSecurityFilterChain(
        HttpSecurity http,
        JwtService jwtService,
        RsqlAccessControlConfigurer accessControl
    ) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(manager -> manager.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .addFilterBefore(new BearerTokenFilter(jwtService), UsernamePasswordAuthenticationFilter.class);
        accessControl.publicEndpoints(http);
        accessControl.accessControl(http);
        http.authorizeHttpRequests(request -> request.anyRequest().denyAll());
        return http.build();
    }
}
