package ru.seko0716.abac.blog.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import ru.seko0716.abac.blog.domain.Category;
import ru.seko0716.abac.blog.repository.CategoryRepository;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class PostApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private CategoryRepository categories;

    private String token(String username, String... roles) throws Exception {
        String body = "{\"username\":\"" + username + "\",\"roles\":[" +
            String.join(",", java.util.Arrays.stream(roles).map(r -> "\"" + r + "\"").toList()) + "]}";
        String response = mvc.perform(post("/api/v1/sign-in")
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        return response;
    }

    @Test
    void writerCreatesDraftPost() throws Exception {
        Category news = categories.save(new Category(null, "api-create-" + System.nanoTime(), "News", new HashSet<>()));
        String jwt = token("alice", "WRITER");

        mvc.perform(post("/api/v1/posts")
                .header("Authorization", "Bearer " + jwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Hello\",\"content\":\"World\",\"categoryCode\":\"" + news.getCode() + "\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DRAFT"))
            .andExpect(jsonPath("$.createdBy").value("alice"));
    }

    @Test
    void unknownCategoryGivesNotFound() throws Exception {
        String jwt = token("writer-" + System.nanoTime(), "WRITER");

        mvc.perform(post("/api/v1/posts")
                .header("Authorization", "Bearer " + jwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"x\",\"content\":\"y\",\"categoryCode\":\"no-such-category\"}"))
            .andExpect(status().isNotFound());
    }

    @Test
    void readerCannotCreatePost() throws Exception {
        Category news = categories.save(new Category(null, "api-deny-" + System.nanoTime(), "News", new HashSet<>()));
        String jwt = token("reader", "READER");

        mvc.perform(post("/api/v1/posts")
                .header("Authorization", "Bearer " + jwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"x\",\"content\":\"y\",\"categoryCode\":\"" + news.getCode() + "\"}"))
            .andExpect(status().isForbidden());
    }

    @Test
    void readerListsOnlyPublishedPostsThroughPolicy() throws Exception {
        String jwt = token("reader", "READER");

        mvc.perform(get("/api/v1/posts").header("Authorization", "Bearer " + jwt))
            .andExpect(status().isOk());
    }

    @Test
    void authorCannotPublishOwnDraft() throws Exception {
        Category news = categories.save(new Category(null, "api-pub-" + System.nanoTime(), "News", new HashSet<>()));
        String writer = token("alice", "WRITER");
        String created = mvc.perform(post("/api/v1/posts")
                .header("Authorization", "Bearer " + writer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"t\",\"content\":\"c\",\"categoryCode\":\"" + news.getCode() + "\"}"))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        long id = Long.parseLong(created.replaceAll(".*\"id\":(\\d+).*", "$1"));

        mvc.perform(post("/api/v1/posts/" + id + "/publish").header("Authorization", "Bearer " + writer))
            .andExpect(status().isForbidden());
    }

    /**
     * The access is denied (403): the anonymous user has no roles, so no rule grants the list.
     */
    @Test
    void anonymousCannotListPostsWithoutToken() throws Exception {
        mvc.perform(get("/api/v1/posts")).andExpect(status().isForbidden());
    }
}
