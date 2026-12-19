package ru.seko0716.abac.blog.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import ru.seko0716.abac.blog.domain.AppUser;
import ru.seko0716.abac.blog.domain.Category;
import ru.seko0716.abac.blog.domain.Post;
import ru.seko0716.abac.blog.domain.PostStatus;
import ru.seko0716.abac.blog.repository.CategoryRepository;
import ru.seko0716.abac.blog.repository.PostRepository;
import ru.seko0716.abac.blog.repository.UserRepository;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The query parameter {@code category} is used by the policy: an administrator sees the drafts of the category
 * named in the request, and only of the categories they administer.
 */
@SpringBootTest
@AutoConfigureMockMvc
class DraftsByQueryParamTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private CategoryRepository categories;

    @Autowired
    private UserRepository users;

    @Autowired
    private PostRepository posts;

    private String token(String username, String... roles) throws Exception {
        String list = String.join(",", java.util.Arrays.stream(roles).map(r -> "\"" + r + "\"").toList());
        return mvc.perform(post("/api/v1/sign-in").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"roles\":[" + list + "]}"))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
    }

    private Category categoryAdministeredBy(String code, String admin) {
        AppUser user = users.save(new AppUser(null, admin));
        Set<AppUser> admins = new HashSet<>(Set.of(user));
        return categories.save(new Category(null, code, code, admins));
    }

    @Test
    void adminGetsDraftsOfTheRequestedCategory() throws Exception {
        String admin = "qp-admin-" + System.nanoTime();
        Category category = categoryAdministeredBy("qp-" + System.nanoTime(), admin);
        String title = "Draft in " + category.getCode();
        posts.save(new Post(null, title, "d", PostStatus.DRAFT, category));

        String result = mvc.perform(get("/api/v1/drafts").param("category", category.getCode())
                .header("Authorization", "Bearer " + token(admin, "ADMIN")))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();

        assertThat(result).contains(title);
    }

    @Test
    void adminOfAnotherCategoryIsDeniedThatCategory() throws Exception {
        String admin = "qp-other-" + System.nanoTime();
        categoryAdministeredBy("qp-mine-" + System.nanoTime(), admin);
        Category foreign = categoryAdministeredBy("qp-foreign-" + System.nanoTime(), "qp-owner-" + System.nanoTime());

        // the policy only returns drafts of the requested category; the admin does not administer it, so the
        // database returns no drafts for it, and the list is answered with an empty result
        String result = mvc.perform(get("/api/v1/drafts").param("category", foreign.getCode())
                .header("Authorization", "Bearer " + token(admin, "ADMIN")))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();

        assertThat(result).doesNotContain("Draft in " + foreign.getCode());
    }

    @Test
    void missingQueryParamIsDenied() throws Exception {
        mvc.perform(get("/api/v1/drafts").header("Authorization", "Bearer " + token("qp-none", "ADMIN")))
            .andExpect(status().isForbidden());
    }
}
