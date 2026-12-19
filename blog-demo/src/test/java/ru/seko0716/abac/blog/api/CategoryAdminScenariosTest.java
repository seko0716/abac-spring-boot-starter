package ru.seko0716.abac.blog.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import ru.seko0716.abac.blog.domain.AppUser;
import ru.seko0716.abac.blog.domain.Category;
import ru.seko0716.abac.blog.repository.CategoryRepository;
import ru.seko0716.abac.blog.repository.UserRepository;

import java.util.HashSet;
import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Category administrators: they publish drafts of their own categories only, and only from DRAFT.
 */
@SpringBootTest
@AutoConfigureMockMvc
class CategoryAdminScenariosTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private CategoryRepository categories;

    @Autowired
    private UserRepository users;

    private String token(String username, String... roles) throws Exception {
        String list = String.join(",", java.util.Arrays.stream(roles).map(r -> "\"" + r + "\"").toList());
        return mvc.perform(post("/api/v1/sign-in").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"roles\":[" + list + "]}"))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
    }

    private long createDraft(String jwt, String title, String categoryCode) throws Exception {
        String body = mvc.perform(post("/api/v1/posts")
                .header("Authorization", "Bearer " + jwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"" + title + "\",\"content\":\"c\",\"categoryCode\":\"" + categoryCode + "\"}"))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        return Long.parseLong(body.replaceAll(".*\"id\":(\\d+).*", "$1"));
    }

    /**
     * Creates a category administered by a new user; returns the category and the administrator's username.
     */
    private Category categoryAdministeredBy(String code, String adminUsername) {
        AppUser admin = users.save(new AppUser(null, adminUsername));
        Set<AppUser> admins = new HashSet<>(Set.of(admin));
        return categories.save(new Category(null, code, code, admins));
    }

    @Test
    void categoryAdminPublishesDraftOfTheirCategory() throws Exception {
        String admin = "admin-pub-" + System.nanoTime();
        Category category = categoryAdministeredBy("cat-pub-" + System.nanoTime(), admin);
        long id = createDraft(token("writer-" + System.nanoTime(), "WRITER"), "Draft", category.getCode());

        mvc.perform(post("/api/v1/posts/" + id + "/publish")
                .header("Authorization", "Bearer " + token(admin, "ADMIN")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PUBLISHED"));
    }

    @Test
    void categoryAdminCannotPublishPostOfOtherCategory() throws Exception {
        String erin = "erin-" + System.nanoTime();
        categoryAdministeredBy("cat-erin-" + System.nanoTime(), erin);
        Category sport = categoryAdministeredBy("cat-sport-" + System.nanoTime(), "frank-" + System.nanoTime());
        long id = createDraft(token("writer-" + System.nanoTime(), "WRITER"), "Sport draft", sport.getCode());

        mvc.perform(post("/api/v1/posts/" + id + "/publish")
                .header("Authorization", "Bearer " + token(erin, "ADMIN")))
            .andExpect(status().isForbidden());
    }

    /**
     * The policy allows publishing only a DRAFT ({@code status=='DRAFT'}), so a second publish is denied by the
     * access rule before the service is called.
     */
    @Test
    void publishedPostCannotBePublishedAgain() throws Exception {
        String admin = "admin-twice-" + System.nanoTime();
        Category category = categoryAdministeredBy("cat-twice-" + System.nanoTime(), admin);
        long id = createDraft(token("writer-" + System.nanoTime(), "WRITER"), "Once", category.getCode());
        String jwt = token(admin, "ADMIN");
        mvc.perform(post("/api/v1/posts/" + id + "/publish").header("Authorization", "Bearer " + jwt))
            .andExpect(status().isOk());

        mvc.perform(post("/api/v1/posts/" + id + "/publish").header("Authorization", "Bearer " + jwt))
            .andExpect(status().isForbidden());
    }
}
