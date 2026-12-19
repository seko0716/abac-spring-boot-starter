package ru.seko0716.abac.rsql.security.policy.configuration;

import org.springframework.data.domain.AuditorAware;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

/**
 * Current user for {@code @CreatedBy} and {@code @LastModifiedBy}.
 * Returns empty when there is no authentication (for example, when data is initialized at startup), instead of
 * failing with a {@link NullPointerException} as {@code CustomAuditAware} from the core module does.
 */
public class SafeAuditorAware implements AuditorAware<String> {

    @Override
    public Optional<String> getCurrentAuditor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication.getName() == null) {
            return Optional.empty();
        }
        return Optional.of(authentication.getName());
    }
}
