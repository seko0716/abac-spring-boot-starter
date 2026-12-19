package ru.seko0716.abac.core.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.PermissionEvaluator;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import ru.seko0716.abac.core.security.policy.PolicyEnforcement;
import ru.seko0716.abac.core.security.policy.Subject;

import java.io.Serializable;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Slf4j
@RequiredArgsConstructor
public class AbacPermissionEvaluator implements PermissionEvaluator {
    public static final String TIME = "time";
    private final DomainObjectResilver domainObjectResilver;
    private final PolicyEnforcement policyEnforcement;

    @Override
    public boolean hasPermission(Authentication authentication, Object targetDomainObject, Object action) {
        String name = authentication.getName();
        try {
            Object domainObject = domainObjectResilver.resolve(targetDomainObject);
            Map<String, Object> environment = Map.of(TIME, Instant.now());
            List<String> roles = authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
            Subject subject = new Subject(name, roles);
            boolean check = policyEnforcement.check(subject, domainObject, action, environment);
            if (log.isDebugEnabled()) {
                log.debug(
                    "user has permission check result: {} to targetDomainObject {}, action {}", check,
                    targetDomainObject, action
                );
            }
            return check;
        } catch (RuntimeException e) {
            log.error(
                "cannot check permission. user {}, targetDomainObject {}, action {}", name, targetDomainObject, action,
                e
            );
            throw new InternalAuthenticationServiceException("cannot check permissions", e);
        }
    }

    @Override
    public boolean hasPermission(
        Authentication authentication, Serializable targetId, String targetType, Object action) {
        String name = authentication.getName();
        try {
            Object domainObject = domainObjectResilver.resolve(targetId, targetType);
            Map<String, Object> environment = Map.of(TIME, Instant.now());

            if (log.isDebugEnabled()) {
                log.debug("hasPermission({},{},{},{})", name, targetId, targetType, action);
            }

            List<String> roles = authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
            Subject subject = new Subject(name, roles);
            boolean check = policyEnforcement.check(subject, domainObject, action, environment);
            if (log.isDebugEnabled()) {
                log.debug(
                    "user has permission check result: {} to targetId {}, targetType {} action {}", check, targetId,
                    targetType, action
                );
            }
            return check;
        } catch (RuntimeException e) {
            log.error(
                "cannot check permission. user {}, targetId {}, targetType {}, action {}", name, targetId, targetType,
                action, e
            );
            throw new InternalAuthenticationServiceException("cannot check permissions", e);
        }
    }
}
