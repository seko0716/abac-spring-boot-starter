package ru.seko0716.abac.core.security.policy;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@AllArgsConstructor
@NoArgsConstructor
public class SecurityAccessContext {
    private Subject subject;
    private Object resource;
    private Object action;
    private Object environment;
}
