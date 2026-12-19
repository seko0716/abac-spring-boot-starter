package ru.seko0716.abac.rsql.security.policy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Every request source reaches the policy: path, query parameter, body; and the collection flag for POST.
 */
@SpringBootTest(
    classes = RequestSourcesMvcTest.App.class,
    properties = {
        "spring.autoconfigure.exclude=" +
            "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration," +
            "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration," +
            "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration",
        "spring.security.abac.access-control[0].method=GET",
        "spring.security.abac.access-control[0].endpoint=/drafts",
        "spring.security.abac.access-control[0].roles=ADMIN",
        "spring.security.abac.access-control[0].action=READ_DRAFT",
        "spring.security.abac.access-control[1].method=GET",
        "spring.security.abac.access-control[1].endpoint=/drafts/{id}",
        "spring.security.abac.access-control[1].roles=ADMIN",
        "spring.security.abac.access-control[1].action=READ_DRAFT",
        "spring.security.abac.access-control[1].resource-type=Draft",
        "spring.security.abac.access-control[2].method=POST",
        "spring.security.abac.access-control[2].endpoint=/drafts/search",
        "spring.security.abac.access-control[2].roles=ADMIN",
        "spring.security.abac.access-control[2].action=READ_DRAFT",
        "spring.security.abac.access-control[2].collection=true",
        "spring.security.abac.policy-provider.file.path=classpath:request-sources-policy.yaml"
    }
)
@AutoConfigureMockMvc
class RequestSourcesMvcTest {

    @Autowired
    private MockMvc mvc;

    private static org.springframework.test.web.servlet.request.RequestPostProcessor admin() {
        return user("dana").authorities(new SimpleGrantedAuthority("ADMIN"));
    }

    @Test
    void queryParamReachesPolicyForList() throws Exception {
        mvc.perform(get("/drafts").param("category", "news").with(admin()))
            .andExpect(status().isOk());
    }

    @Test
    void missingQueryParamDeniesList() throws Exception {
        mvc.perform(get("/drafts").with(admin()))
            .andExpect(status().isForbidden());
    }

    @Test
    void queryParamReachesPolicyForSingleResource() throws Exception {
        mvc.perform(get("/drafts/1").param("category", "news").with(admin()))
            .andExpect(status().isOk());
        mvc.perform(get("/drafts/1").param("category", "sport").with(admin()))
            .andExpect(status().isForbidden());
    }

    @Test
    void collectionFlagLetsPostBodySearchBeAList() throws Exception {
        mvc.perform(post("/drafts/search").param("category", "news")
                .contentType("application/json").content("{\"filter\":\"status=='DRAFT'\"}").with(admin()))
            .andExpect(status().isOk());
    }

    @Test
    void anonymousIsDenied() throws Exception {
        mvc.perform(get("/drafts").param("category", "news")).andExpect(status().isForbidden());
    }

    @SpringBootApplication
    static class App {
    }
}
