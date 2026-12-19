package ru.seko0716.abac.blog.api;

import io.github.perplexhub.rsql.QuerySupport;
import io.github.perplexhub.rsql.SortSupport;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.seko0716.abac.blog.service.PostService;
import ru.seko0716.abac.core.security.policy.RsqlQuerySupportBuilder;

import java.util.List;

/**
 * Search with the RSQL filter and sort in the body. The access rule of this endpoint is a collection, so the
 * policies of the user are added to the filter in the database.
 */
@RestController
@RequestMapping("/api/v1/posts/search")
public class PostSearchController {

    private final PostService service;
    private final RsqlQuerySupportBuilder rsql;

    public PostSearchController(PostService service, RsqlQuerySupportBuilder rsql) {
        this.service = service;
        this.rsql = rsql;
    }

    @PostMapping
    public List<PostController.PostDto> search(@RequestBody SearchRequest request) {
        QuerySupport filter = rsql.buildQuerySupport(request.filter(), PostController.FIELD_MAP);
        SortSupport sort = rsql.buildSortSupport(request.sort(), PostController.FIELD_MAP);
        return service.list(filter, sort, request.page() == null ? 0 : request.page(),
                request.size() == null ? 10 : request.size())
            .stream().map(PostController.PostDto::of).toList();
    }

    public record SearchRequest(String filter, String sort, Integer page, Integer size) {
    }
}
