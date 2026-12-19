package ru.seko0716.abac.rsql.security.policy;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.BindHandler;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.handler.NoUnboundElementsBindHandler;
import org.springframework.boot.context.properties.bind.UnboundConfigurationPropertiesException;
import org.springframework.boot.context.properties.source.ConfigurationPropertySource;

import java.util.List;
import java.util.Optional;

/**
 * Configuration under {@code spring.security.abac}. There is no {@code expression} field: access rules are written
 * as RSQL policies, so unknown fields (including the removed {@code expression} and {@code rsqlCondition}) fail
 * the application start.
 */
@Data
@ConfigurationProperties("spring.security.abac")
public class RsqlAbacProperties {
    private List<String> publicEndpoints = List.of();
    private List<AccessControl> accessControl = List.of();
    private PolicyProviderProperty policyProvider = new PolicyProviderProperty();

    /**
     * Binds the properties strictly: any unknown key under {@code spring.security.abac} fails the binding.
     * Plain {@link Binder} ignores unknown keys, which would silently drop removed fields such as
     * {@code expression} or {@code rsqlCondition}.
     *
     * @throws UnboundConfigurationPropertiesException if the source contains a key that is not a property of this class
     */
    public static RsqlAbacProperties bind(Iterable<ConfigurationPropertySource> sources) {
        return new Binder(sources)
            .bind("spring.security.abac", Bindable.of(RsqlAbacProperties.class),
                new NoUnboundElementsBindHandler(BindHandler.DEFAULT))
            .orElseGet(RsqlAbacProperties::new);
    }

    /**
     * One API rule: the endpoint is protected by roles and/or by an RSQL policy for the {@code action}.
     *
     * @param method                   HTTP method
     * @param endpoint                 path pattern
     * @param roles                    roles allowed for the endpoint; {@code PERMIT_ALL} and {@code DENY_ALL} are supported
     * @param action                   operation name used in the policies, e.g. {@code UPDATE_POST}; empty means no policy check
     * @param resourceType             entity name for the resource loader, e.g. {@code Post}
     * @param managerApplicationOption how roles and policy results are combined: {@code ALL_OF} (default) or {@code ANY_OF}
     */
    public record AccessControl(
        String method,
        String endpoint,
        List<String> roles,
        String action,
        String resourceType,
        ManagerApplicationOption managerApplicationOption,
        boolean collection
    ) {
        /**
         * Canonical constructor for binding: Spring Boot binds records through it when several constructors exist.
         */
        @org.springframework.boot.context.properties.bind.ConstructorBinding
        public AccessControl {
            managerApplicationOption = Optional.ofNullable(managerApplicationOption)
                .orElse(ManagerApplicationOption.ALL_OF);
            roles = roles == null ? List.of() : roles;
        }

        public AccessControl(
            String method, String endpoint, List<String> roles, String action, String resourceType,
            ManagerApplicationOption managerApplicationOption
        ) {
            this(method, endpoint, roles, action, resourceType, managerApplicationOption, false);
        }
    }

    public enum ManagerApplicationOption {
        ALL_OF,
        ANY_OF
    }

    @Data
    public static class PolicyProviderProperty {
        private FileProperty file = new FileProperty();
    }

    @Data
    public static class FileProperty {
        /** Path to the YAML file with RSQL policies: a file path or a {@code classpath:} / {@code file:} URL. */
        private String path;
    }
}
