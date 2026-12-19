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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Authors and readers: authors edit only their own posts; readers see only published posts.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuthorAndReaderScenariosTest {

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

    private Category categoryWithoutAdmins(String code) {
        return categories.save(new Category(null, code, code, new HashSet<>()));
    }

    @Test
    void authorUpdatesOwnPostButNotOthers() throws Exception {
        Category news = categoryWithoutAdmins("news-" + System.nanoTime());
        String alice = token("alice-" + System.nanoTime(), "WRITER");
        String bob = token("bob-" + System.nanoTime(), "WRITER");
        long id = createDraft(alice, "Mine", news.getCode());

        mvc.perform(put("/api/v1/posts/" + id).header("Authorization", "Bearer " + alice)
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Changed\",\"content\":\"c\"}"))
            .andExpect(status().isOk());
        mvc.perform(put("/api/v1/posts/" + id).header("Authorization", "Bearer " + bob)
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Hacked\",\"content\":\"c\"}"))
            .andExpect(status().isForbidden());
    }

    @Test
    void readerSeesDraftAsForbiddenAndAuthorSeesOwnDraft() throws Exception {
        Category news = categoryWithoutAdmins("draft-" + System.nanoTime());
        String alice = "alice-" + System.nanoTime();
        long draft = createDraft(token(alice, "WRITER"), "Draft", news.getCode());

        mvc.perform(get("/api/v1/posts/" + draft).header("Authorization", "Bearer " + token("reader-" + System.nanoTime(), "READER")))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/posts/" + draft).header("Authorization", "Bearer " + token(alice, "WRITER")))
            .andExpect(status().isOk());
    }

    @Test
    void postWithoutAdminsIsStillVisibleToItsAuthorInList() throws Exception {
        Category orphan = categoryWithoutAdmins("orphan-" + System.nanoTime());
        String author = "orphan-author-" + System.nanoTime();
        createDraft(token(author, "WRITER"), "No admins here", orphan.getCode());

        String list = mvc.perform(get("/api/v1/posts")
                .param("filter", "category.code=='" + orphan.getCode() + "'")
                .header("Authorization", "Bearer " + token(author, "WRITER")))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();

        assertThat(list).contains("No admins here");
    }
}
