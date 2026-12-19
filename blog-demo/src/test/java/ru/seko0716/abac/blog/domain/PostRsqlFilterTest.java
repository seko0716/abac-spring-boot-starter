package ru.seko0716.abac.blog.domain;

import io.github.perplexhub.rsql.QuerySupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.security.test.context.support.WithMockUser;
import ru.seko0716.abac.blog.repository.CategoryRepository;
import ru.seko0716.abac.blog.repository.PostRepository;
import ru.seko0716.abac.blog.repository.UserRepository;
import ru.seko0716.abac.core.security.policy.RsqlQuerySupportBuilder;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks that RSQL filters work in the database, including filters through the category admins relation.
 */
@SpringBootTest
@WithMockUser(username = "system")
class PostRsqlFilterTest {

    @Autowired
    private PostRepository posts;

    @Autowired
    private CategoryRepository categories;

    @Autowired
    private UserRepository users;

    @Autowired
    private RsqlQuerySupportBuilder builder;

    @Test
    void filtersPostsByStatusInDatabase() {
        Category c = categories.save(new Category(null, "filter-status", "Status", new HashSet<>()));
        posts.save(new Post(null, "a", "x", PostStatus.DRAFT, c));
        posts.save(new Post(null, "b", "y", PostStatus.PUBLISHED, c));

        List<String> titles = find("category.code=='filter-status';status==PUBLISHED");

        assertThat(titles).containsExactly("b");
    }

    @Test
    void filtersPostsByCategoryAdminThroughRelation() {
        Set<AppUser> admins = new HashSet<>();
        admins.add(users.save(new AppUser(null, "dana")));
        Category c = categories.save(new Category(null, "filter-admin", "Admin", admins));
        posts.save(new Post(null, "under-dana", "x", PostStatus.DRAFT, c));

        List<String> titles = find("category.admins.username=='dana'");

        assertThat(titles).contains("under-dana");
    }

    private List<String> find(String rsql) {
        QuerySupport filter = builder.buildQuerySupport(rsql, Map.of());
        Slice<Post> slice = posts.findAllBy(filter, builder.buildSortSupport("", Map.of()), Pageable.ofSize(100));
        return slice.getContent().stream().map(Post::getTitle).toList();
    }
}
