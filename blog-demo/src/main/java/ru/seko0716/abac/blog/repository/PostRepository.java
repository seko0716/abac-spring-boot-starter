package ru.seko0716.abac.blog.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.seko0716.abac.blog.domain.Post;
import ru.seko0716.abac.core.security.repository.JpaAbacRepository;

/**
 * Posts. {@link JpaAbacRepository} adds the RSQL filters of the current user's policies to list queries.
 */
public interface PostRepository extends JpaRepository<Post, Long>, JpaAbacRepository<Post, Long> {
}
