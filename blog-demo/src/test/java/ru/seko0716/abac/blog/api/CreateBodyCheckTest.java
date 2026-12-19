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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Creation checks the request body: the policy allows creating only drafts, so a body with another status is denied.
 */
@SpringBootTest
@AutoConfigureMockMvc
class CreateBodyCheckTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private CategoryRepository categories;

    private String token(String username, String... roles) throws Exception {
        String list = String.join(",", java.util.Arrays.stream(roles).map(r -> "\"" + r + "\"").toList());
        return mvc.perform(post("/api/v1/sign-in").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"roles\":[" + list + "]}"))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
    }

    private String categoryCode() {
        return categories.save(new Category(null, "body-" + System.nanoTime(), "Body", new HashSet<>())).getCode();
    }

    @Test
    void draftBodyIsCreated() throws Exception {
        String code = categoryCode();
        mvc.perform(post("/api/v1/posts")
                .header("Authorization", "Bearer " + token("alice-" + System.nanoTime(), "WRITER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"t\",\"content\":\"c\",\"categoryCode\":\"" + code + "\",\"status\":\"DRAFT\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void publishedBodyIsDenied() throws Exception {
        String code = categoryCode();
        mvc.perform(post("/api/v1/posts")
                .header("Authorization", "Bearer " + token("alice-" + System.nanoTime(), "WRITER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"t\",\"content\":\"c\",\"categoryCode\":\"" + code + "\",\"status\":\"PUBLISHED\"}"))
            .andExpect(status().isForbidden());
    }
}
