package ru.seko0716.abac.rsql.security.policy;

import jakarta.servlet.ServletInputStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.seko0716.abac.core.security.provider.EntityAbacInfoProvider;

import java.io.IOException;
import java.io.Serializable;
import java.util.Map;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A create rule checks the request body through the entity provider: only a body with status DRAFT is allowed.
 */
@SpringBootTest(
    classes = BodyCheckMvcTest.App.class,
    properties = {
        "spring.autoconfigure.exclude=" +
            "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration," +
            "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration," +
            "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration",
        "spring.security.abac.access-control[0].method=POST",
        "spring.security.abac.access-control[0].endpoint=/drafts",
        "spring.security.abac.access-control[0].roles=WRITER",
        "spring.security.abac.access-control[0].action=CREATE_DRAFT",
        "spring.security.abac.access-control[0].resource-type=CreateDraft",
        "spring.security.abac.policy-provider.file.path=classpath:body-check-policy.yaml"
    }
)
@AutoConfigureMockMvc
class BodyCheckMvcTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void draftBodyIsAllowed() throws Exception {
        mvc.perform(post("/drafts").with(user("alice").authorities(
                new org.springframework.security.core.authority.SimpleGrantedAuthority("WRITER")))
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DRAFT\"}"))
            .andExpect(status().isOk());
    }

    @Test
    void publishedBodyIsDenied() throws Exception {
        mvc.perform(post("/drafts").with(user("alice").authorities(
                new org.springframework.security.core.authority.SimpleGrantedAuthority("WRITER")))
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"PUBLISHED\"}"))
            .andExpect(status().isForbidden());
    }

    @SpringBootApplication
    static class App {

        @Bean
        DraftController draftController() {
            return new DraftController();
        }

        @Bean
        DraftBodyProvider draftBodyProvider() {
            return new DraftBodyProvider();
        }
    }

    @RestController
    static class DraftController {
        @PostMapping("/drafts")
        String create() {
            return "created";
        }
    }

    /**
     * Reads the body and returns it as the resource: the policy condition then checks its {@code status}.
     */
    static class DraftBodyProvider implements EntityAbacInfoProvider {

        @Override
        public Object provide(ServletInputStream inputStream) {
            try {
                String body = new String(inputStream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                return Map.of("status", body.contains("\"DRAFT\"") ? "DRAFT" : "PUBLISHED");
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        public Object provide(Serializable targetId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public String entity() {
            return "CreateDraft";
        }
    }
}
