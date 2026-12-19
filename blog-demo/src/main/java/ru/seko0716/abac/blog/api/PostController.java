package ru.seko0716.abac.blog.api;

import io.github.perplexhub.rsql.QuerySupport;
import io.github.perplexhub.rsql.SortSupport;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.seko0716.abac.blog.domain.Post;
import ru.seko0716.abac.blog.service.PostService;
import ru.seko0716.abac.core.security.policy.RsqlQuerySupportBuilder;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/posts")
public class PostController {

    public static final Map<String, String> FIELD_MAP = Map.of(
        "categoryCode", "category.code",
        "author", "createdBy"
    );

    private final PostService service;
    private final RsqlQuerySupportBuilder rsql;

    public PostController(PostService service, RsqlQuerySupportBuilder rsql) {
        this.service = service;
        this.rsql = rsql;
    }

    /**
     * List: the ABAC policies are added to {@code filter} as SQL conditions joined with OR.
     */
    @GetMapping
    public List<PostDto> list(
        @RequestParam(value = "filter", defaultValue = "", required = false) String filter,
        @RequestParam(value = "sort", defaultValue = "id,asc", required = false) String sort,
        @RequestParam(value = "page", defaultValue = "0") int page,
        @RequestParam(value = "size", defaultValue = "10") int size
    ) {
        QuerySupport filterSupport = rsql.buildQuerySupport(filter, FIELD_MAP);
        SortSupport sortSupport = rsql.buildSortSupport(sort, FIELD_MAP);
        return service.list(filterSupport, sortSupport, page, size).stream().map(PostDto::of).toList();
    }

    @GetMapping("/{id}")
    public PostDto get(@PathVariable Long id) {
        return PostDto.of(service.get(id));
    }

    @PostMapping
    public PostDto create(@RequestBody CreatePostRequest request) {
        Post post = service.create(request.title(), request.content(), request.categoryCode());
        return PostDto.of(post);
    }

    @PutMapping("/{id}")
    public PostDto update(@PathVariable Long id, @RequestBody UpdatePostRequest request) {
        return PostDto.of(service.update(id, request.title(), request.content()));
    }

    @PostMapping("/{id}/publish")
    public PostDto publish(@PathVariable Long id) {
        return PostDto.of(service.publish(id));
    }

    public record CreatePostRequest(String title, String content, String categoryCode) {
    }

    public record UpdatePostRequest(String title, String content) {
    }

    public record PostDto(Long id, String title, String content, String status, String category, String createdBy) {
        public static PostDto of(Post post) {
            return new PostDto(post.getId(), post.getTitle(), post.getContent(), post.getStatus().name(),
                post.getCategory().getCode(), post.getCreatedBy());
        }
    }
}
