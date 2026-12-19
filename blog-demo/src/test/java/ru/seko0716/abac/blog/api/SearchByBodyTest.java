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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The RSQL filter comes in the request body and is run in the database together with the policies of the user.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SearchByBodyTest {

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

    private String search(String jwt, String body) throws Exception {
        return mvc.perform(post("/api/v1/posts/search")
                .header("Authorization", "Bearer " + jwt)
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
    }

    @Test
    void bodyFilterAndPoliciesApplyTogetherInDatabase() throws Exception {
        String admin = "search-admin-" + System.nanoTime();
        AppUser adminUser = users.save(new AppUser(null, admin));
        Set<AppUser> admins = new HashSet<>(Set.of(adminUser));
        Category category = categories.save(new Category(null, "search-" + System.nanoTime(), "Search", admins));
        String title = "Searched " + System.nanoTime();
        posts.save(new Post(null, title, "draft", PostStatus.DRAFT, category));
        posts.save(new Post(null, "Other " + System.nanoTime(), "draft", PostStatus.DRAFT, category));

        String result = search(token(admin, "ADMIN"),
            "{\"filter\":\"category.code=='" + category.getCode() + "';title=='" + title + "'\",\"sort\":\"id,desc\"}");

        assertThat(result).contains(title);
        assertThat(result).doesNotContain("Other ");
    }

    @Test
    void userWithoutPolicyGetsNoPostsFromOtherCategory() throws Exception {
        String reader = "search-reader-" + System.nanoTime();
        String result = search(token(reader, "READER"),
            "{\"filter\":\"status=='DRAFT'\"}");

        assertThat(result).doesNotContain("\"status\":\"DRAFT\"");
    }
}
