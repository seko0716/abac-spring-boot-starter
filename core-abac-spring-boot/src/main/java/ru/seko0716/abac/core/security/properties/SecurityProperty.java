package ru.seko0716.abac.core.security.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;
import java.util.Optional;

@Data
@ConfigurationProperties("spring.security.abac")
public class SecurityProperty {
    private List<String> publicEndpoints;
    private List<AccessControlProperty> accessControl;

    public record AccessControlProperty(
        String method,
        String endpoint,
        String expression,
        String resourceType,
        List<String> roles,
        ManagerApplicationOption managerApplicationOption
    ) {
        public AccessControlProperty(
            String method, String endpoint, String expression, String resourceType, List<String> roles,
            ManagerApplicationOption managerApplicationOption
        ) {
            this.method = method;
            this.endpoint = endpoint;
            this.expression = expression;
            this.resourceType = resourceType;
            this.roles = roles;
            this.managerApplicationOption =
                Optional.ofNullable(managerApplicationOption).orElse(ManagerApplicationOption.ALL_OF);
        }
    }

    public enum ManagerApplicationOption {
        ALL_OF,
        ANY_OF
    }

}
