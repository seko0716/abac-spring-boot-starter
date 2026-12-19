package ru.seko0716.abac.blog.domain;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import ru.seko0716.abac.blog.repository.CategoryRepository;
import ru.seko0716.abac.blog.repository.PostRepository;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class PostTest {

    @Autowired
    private PostRepository posts;

    @Autowired
    private CategoryRepository categories;

    @Test
    @WithMockUser(username = "alice")
    void newPostIsDraftAndRecordsAuthor() {
        Category news = categories.save(new Category(null, "news-post", "News", new java.util.HashSet<>()));

        Post saved = posts.save(new Post(null, "Hello", "World", PostStatus.DRAFT, news));

        Post loaded = posts.findById(saved.getId()).orElseThrow();
        assertThat(loaded.getStatus()).isEqualTo(PostStatus.DRAFT);
        assertThat(loaded.getCategory().getCode()).isEqualTo("news-post");
        assertThat(loaded.getCreatedBy()).isEqualTo("alice");
    }

    @Test
    @WithMockUser(username = "alice")
    void createdByIsNotChangedOnUpdate() {
        Category news = categories.save(new Category(null, "news-update", "News", new java.util.HashSet<>()));
        Post saved = posts.save(new Post(null, "Draft", "text", PostStatus.DRAFT, news));

        saved.setTitle("Changed");
        posts.save(saved);

        assertThat(posts.findById(saved.getId()).orElseThrow().getCreatedBy()).isEqualTo("alice");
    }
}
