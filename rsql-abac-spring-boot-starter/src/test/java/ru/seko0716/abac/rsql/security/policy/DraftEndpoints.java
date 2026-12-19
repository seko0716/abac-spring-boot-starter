package ru.seko0716.abac.rsql.security.policy;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints used by {@link RequestSourcesMvcTest}.
 */
@RestController
class DraftEndpoints {

    @GetMapping("/drafts")
    String list() {
        return "list";
    }

    @GetMapping("/drafts/{id}")
    String one(@PathVariable String id) {
        return id;
    }

    @PostMapping("/drafts/search")
    String search(@RequestBody String body) {
        return "search";
    }
}
