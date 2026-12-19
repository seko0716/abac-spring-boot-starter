package ru.seko0716.abac.rsql.security.policy;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints used by {@link RsqlAccessControlMvcTest}.
 */
@RestController
class TestEndpoints {

    @GetMapping("/public/info")
    String info() {
        return "public";
    }

    @GetMapping("/secret")
    String secret() {
        return "secret";
    }

    @GetMapping("/private")
    String priv() {
        return "private";
    }

    @GetMapping("/anyone")
    String anyone() {
        return "anyone";
    }
}
