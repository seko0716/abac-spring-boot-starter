package ru.seko0716.abac.blog.domain;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import ru.seko0716.abac.blog.repository.CategoryRepository;
import ru.seko0716.abac.blog.repository.UserRepository;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class CategoryAdminsTest {

    @Autowired
    private UserRepository users;

    @Autowired
    private CategoryRepository categories;

    @Test
    void categoryKeepsItsAdmins() {
        AppUser alice = users.save(new AppUser(null, "alice"));
        AppUser bob = users.save(new AppUser(null, "bob"));
        categories.save(new Category(null, "tech", "Technology", Set.of(alice, bob)));

        Category loaded = categories.findByCode("tech").orElseThrow();

        assertThat(loaded.getAdmins()).extracting(AppUser::getUsername).containsExactlyInAnyOrder("alice", "bob");
    }

    @Test
    void adminsAreSharedAcrossCategories() {
        AppUser carol = users.save(new AppUser(null, "carol"));
        categories.save(new Category(null, "news", "News", Set.of(carol)));
        categories.save(new Category(null, "sport", "Sport", Set.of(carol)));

        List<Category> adminOf = categories.findAllByAdminsUsername("carol");

        assertThat(adminOf).extracting(Category::getCode).containsExactlyInAnyOrder("news", "sport");
    }
}
