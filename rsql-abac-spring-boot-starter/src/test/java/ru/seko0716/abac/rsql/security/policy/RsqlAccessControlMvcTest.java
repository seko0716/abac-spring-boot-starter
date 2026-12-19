package ru.seko0716.abac.rsql.security.policy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import org.springframework.security.core.authority.SimpleGrantedAuthority;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end check of {@code access-control} through the real filter chain.
 */
@SpringBootTest(
    classes = RsqlAccessControlMvcTest.App.class,
    properties = {
        "spring.autoconfigure.exclude=" +
            "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration," +
            "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration," +
            "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration",
        "spring.security.abac.public-endpoints[0]=/public/**",
        "spring.security.abac.access-control[0].method=GET",
        "spring.security.abac.access-control[0].endpoint=/secret",
        "spring.security.abac.access-control[0].roles=ADMIN",
        "spring.security.abac.access-control[1].method=GET",
        "spring.security.abac.access-control[1].endpoint=/private",
        "spring.security.abac.access-control[1].roles=DENY_ALL",
        "spring.security.abac.access-control[2].method=GET",
        "spring.security.abac.access-control[2].endpoint=/anyone",
        "spring.security.abac.access-control[2].roles=PERMIT_ALL",
        "spring.security.abac.policy-provider.file.path=classpath:rsql-policy-test.yaml"
    }
)
@AutoConfigureMockMvc
class RsqlAccessControlMvcTest {

    @Autowired
    private MockMvc mvc;

    private static SimpleGrantedAuthority authority(String name) {
        return new SimpleGrantedAuthority(name);
    }

    @Test
    void publicEndpointIsOpenWithoutAuthentication() throws Exception {
        mvc.perform(get("/public/info")).andExpect(status().isOk());
    }

    @Test
    void endpointRequiresRoleAndDeniesOthers() throws Exception {
        mvc.perform(get("/secret").with(user("alice").authorities(authority("USER"))))
            .andExpect(status().isForbidden());
        mvc.perform(get("/secret").with(user("admin").authorities(authority("ADMIN"))))
            .andExpect(status().isOk());
    }

    @Test
    void denyAllBlocksEveryoneIncludingAdmin() throws Exception {
        mvc.perform(get("/private").with(user("admin").authorities(authority("ADMIN"))))
            .andExpect(status().isForbidden());
    }

    @Test
    void permitAllAllowsAnonymous() throws Exception {
        mvc.perform(get("/anyone")).andExpect(status().isOk());
    }

    @Test
    void anyOtherEndpointIsDeniedByDefault() throws Exception {
        mvc.perform(get("/unknown").with(user("admin").authorities(authority("ADMIN"))))
            .andExpect(status().isForbidden());
    }

    @SpringBootApplication
    static class App {
    }
}
