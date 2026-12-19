package ru.seko0716.abac.core.security.policy;

import java.util.List;

public record Subject(String username, List<String> roles) {
}
