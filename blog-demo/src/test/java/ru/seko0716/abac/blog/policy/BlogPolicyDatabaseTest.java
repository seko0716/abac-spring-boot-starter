package ru.seko0716.abac.blog.policy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithMockUser;
import ru.seko0716.abac.blog.domain.AppUser;
import ru.seko0716.abac.blog.domain.Category;
import ru.seko0716.abac.blog.domain.Post;
import ru.seko0716.abac.blog.domain.PostStatus;
import ru.seko0716.abac.blog.repository.CategoryRepository;
import ru.seko0716.abac.blog.repository.PostRepository;
import ru.seko0716.abac.blog.repository.UserRepository;
import ru.seko0716.abac.core.security.RsqlFilterContextHolder;
import ru.seko0716.abac.core.security.policy.RsqlQuerySupportBuilder;
import ru.seko0716.abac.core.security.policy.Subject;
import ru.seko0716.abac.rsql.security.policy.RsqlPolicyEnforcement;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks that list queries return exactly what the policies allow: the policy conditions are published by
 * {@link RsqlPolicyEnforcement} and applied by {@code JpaAbacRepositoryImpl} in the database.
 */
@SpringBootTest
@WithMockUser(username = "system")
class BlogPolicyDatabaseTest {

    @Autowired
    private PostRepository posts;

    @Autowired
    private CategoryRepository categories;

    @Autowired
    private UserRepository users;

    @Autowired
    private RsqlPolicyEnforcement enforcement;

    @Autowired
    private RsqlQuerySupportBuilder builder;

    private Category news;

    @BeforeEach
    void setUp() {
        RsqlFilterContextHolder.clearRsqlContext();
        AppUser dana = users.save(new AppUser(null, "dana-" + System.nanoTime()));
        Set<AppUser> admins = new HashSet<>(Set.of(dana));
        news = categories.save(new Category(null, "news-" + System.nanoTime(), "News", admins));
        Category other = categories.save(new Category(null, "other-" + System.nanoTime(), "Other", new HashSet<>()));

        post("published by alice", PostStatus.PUBLISHED, "alice", news);
        post("draft by alice", PostStatus.DRAFT, "alice", news);
        post("draft by bob", PostStatus.DRAFT, "bob", news);
        post("draft in other", PostStatus.DRAFT, "bob", other);
    }

    /**
     * {@code createdBy} is filled by auditing from the current user, so the post is saved as its author.
     */
    private void post(String title, PostStatus status, String author, Category category) {
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(author, null, List.of()));
        try {
            posts.save(new Post(null, title, "x", status, category));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private List<String> listAs(Subject subject, String ownerRsql) {
        enforcement.check(subject, Map.of(), "READ_POST", Map.of());
        var filter = builder.buildQuerySupport(ownerRsql, Map.of());
        var sort = builder.buildSortSupport("", Map.of());
        return posts.findAllBy(filter, sort, Pageable.ofSize(100)).getContent().stream()
            .map(Post::getTitle)
            .toList();
    }

    @Test
    void readerSeesOnlyPublishedPosts() {
        Subject reader = new Subject("reader", List.of("READER"));

        assertThat(listAs(reader, "category.code=='" + news.getCode() + "'"))
            .containsExactly("published by alice");
    }

    @Test
    void authorSeesOwnPostsOfAnyStatus() {
        Subject alice = new Subject("alice", List.of("WRITER"));

        assertThat(listAs(alice, "category.code=='" + news.getCode() + "'"))
            .containsExactlyInAnyOrder("published by alice", "draft by alice");
    }

    @Test
    void categoryAdminSeesAllPostsOfTheirCategoriesOnly() {
        Subject dana = new Subject(news.getAdmins().iterator().next().getUsername(), List.of("ADMIN"));

        assertThat(listAs(dana, "category.code=='" + news.getCode() + "'"))
            .containsExactlyInAnyOrder("published by alice", "draft by alice", "draft by bob");
        assertThat(listAs(dana, "status=='DRAFT'"))
            .containsExactlyInAnyOrder("draft by alice", "draft by bob");
    }
}
