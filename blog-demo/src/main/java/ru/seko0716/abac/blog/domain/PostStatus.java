package ru.seko0716.abac.blog.domain;

/**
 * Lifecycle of a post. A new post is a {@link #DRAFT}; an administrator of its category publishes it.
 */
public enum PostStatus {
    DRAFT,
    PUBLISHED
}
