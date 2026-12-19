package ru.seko0716.abac.core.security.provider;

import jakarta.servlet.ServletInputStream;

import java.io.Serializable;

public interface EntityAbacInfoProvider {
    Object provide(ServletInputStream inputStream);

    Object provide(Serializable targetId);

    String entity();
}
