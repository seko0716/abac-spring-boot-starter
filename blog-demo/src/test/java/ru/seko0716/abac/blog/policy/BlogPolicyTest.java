package ru.seko0716.abac.blog.policy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import ru.seko0716.abac.blog.domain.Category;
import ru.seko0716.abac.blog.domain.Post;
import ru.seko0716.abac.blog.domain.PostStatus;
import ru.seko0716.abac.core.security.policy.Subject;
import ru.seko0716.abac.rsql.security.policy.RsqlPolicyEnforcement;

import java.util.HashSet;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks the blog policies in memory, on the same objects that the services check.
 */
@SpringBootTest
class BlogPolicyTest {

    private static final Subject READER = new Subject("reader", List.of("READER"));
    private static final Subject AUTHOR = new Subject("alice", List.of("WRITER"));
    private static final Subject OTHER_AUTHOR = new Subject("bob", List.of("WRITER"));
    private static final Subject CATEGORY_ADMIN = new Subject("dana", List.of("ADMIN"));

    @Autowired
    private RsqlPolicyEnforcement enforcement;

    private static Post post(String author, PostStatus status, String categoryCode, String adminOfCategory) {
        Category category = new Category(1L, categoryCode, categoryCode, new HashSet<>());
        Post post = new Post(1L, "t", "c", status, category);
        post.setCreatedBy(author);
        return post;
    }

    private Map<String, Object> view(Post post) {
        return Map.of(
            "status", post.getStatus().name(),
            "createdBy", post.getCreatedBy(),
            "category", Map.of("code", post.getCategory().getCode())
        );
    }

    @Test
    void readerSeesPublishedPostOnly() {
        assertThat(enforcement.check(READER, view(post("alice", PostStatus.PUBLISHED, "news", null)),
            "READ_POST", Map.of())).isTrue();
        assertThat(enforcement.check(READER, view(post("alice", PostStatus.DRAFT, "news", null)),
            "READ_POST", Map.of())).isFalse();
    }

    @Test
    void authorReadsOwnDraft() {
        assertThat(enforcement.check(AUTHOR, view(post("alice", PostStatus.DRAFT, "news", null)),
            "READ_POST", Map.of())).isTrue();
    }

    @Test
    void authorDoesNotReadOthersDraft() {
        assertThat(enforcement.check(OTHER_AUTHOR, view(post("alice", PostStatus.DRAFT, "news", null)),
            "READ_POST", Map.of())).isFalse();
    }

    @Test
    void authorUpdatesOwnPostOnly() {
        assertThat(enforcement.check(AUTHOR, view(post("alice", PostStatus.DRAFT, "news", null)),
            "UPDATE_POST", Map.of())).isTrue();
        assertThat(enforcement.check(OTHER_AUTHOR, view(post("alice", PostStatus.DRAFT, "news", null)),
            "UPDATE_POST", Map.of())).isFalse();
    }
}
