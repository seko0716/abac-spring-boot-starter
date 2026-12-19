package ru.seko0716.abac.blog.configuration;

import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import ru.seko0716.abac.core.security.repository.JpaAbacRepositoryImpl;

/**
 * Repositories use {@link JpaAbacRepositoryImpl}, so that RSQL policy filters are added to list queries.
 */
@Configuration
@EntityScan(basePackages = "ru.seko0716.abac.blog.domain")
@EnableJpaRepositories(
    repositoryBaseClass = JpaAbacRepositoryImpl.class,
    basePackages = "ru.seko0716.abac.blog.repository"
)
public class JpaConfiguration {
}
