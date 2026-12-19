package ru.seko0716.abac.blog.api;

import io.github.perplexhub.rsql.QuerySupport;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.seko0716.abac.blog.service.PostService;
import ru.seko0716.abac.core.security.policy.RsqlQuerySupportBuilder;

import java.util.List;

/**
 * Drafts of a category. The category comes in the query parameter, and the policy {@code READ_DRAFT} checks that
 * the caller administers it; the policy's condition is added to the database query.
 */
@RestController
@RequestMapping("/api/v1/drafts")
public class DraftController {

    private final PostService service;
    private final RsqlQuerySupportBuilder rsql;

    public DraftController(PostService service, RsqlQuerySupportBuilder rsql) {
        this.service = service;
        this.rsql = rsql;
    }

    @GetMapping
    public List<PostController.PostDto> drafts(@RequestParam("category") String category) {
        QuerySupport filter = rsql.buildQuerySupport("status=='DRAFT';category.code=='" + category + "'",
            PostController.FIELD_MAP);
        return service.list(filter, rsql.buildSortSupport("id,asc", PostController.FIELD_MAP), 0, 100)
            .stream().map(PostController.PostDto::of).toList();
    }
}
