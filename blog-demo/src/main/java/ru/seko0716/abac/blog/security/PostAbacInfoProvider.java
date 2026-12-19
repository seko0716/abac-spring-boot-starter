package ru.seko0716.abac.blog.security;

import tools.jackson.core.type.TypeReference;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import jakarta.servlet.ServletInputStream;
import org.springframework.stereotype.Component;
import ru.seko0716.abac.blog.domain.AppUser;
import ru.seko0716.abac.blog.domain.Post;
import ru.seko0716.abac.blog.service.PostService;
import ru.seko0716.abac.core.security.provider.EntityAbacInfoProvider;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * Gives the policies the fields of a post: status, author and the category with its administrators.
 * The post is loaded by id from the path; the request body is not used, because it can be forged.
 */
@Component
public class PostAbacInfoProvider implements EntityAbacInfoProvider {

    public static final String ENTITY = "Post";
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };
    private final PostService postService;
    private final ObjectMapper objectMapper;

    public PostAbacInfoProvider(PostService postService, ObjectMapper objectMapper) {
        this.postService = postService;
        this.objectMapper = objectMapper;
    }

    /**
     * Creation: the body is the new post. Its status is what the policy checks; the body can not set the author,
     * the author is always the current user.
     */
    @Override
    public Object provide(ServletInputStream inputStream) {
        try {
            Map<String, Object> body = objectMapper.readValue(inputStream, MAP_TYPE);
            String status = body.get("status") == null ? "DRAFT" : String.valueOf(body.get("status"));
            return Map.of("status", status);
        } catch (JacksonException e) {
            throw new IllegalArgumentException("request body is not a post", e);
        }
    }

    @Override
    public Object provide(Serializable targetId) {
        Post post = postService.get(Long.valueOf(targetId.toString()));
        return toView(post);
    }

    @Override
    public String entity() {
        return ENTITY;
    }

    static Map<String, Object> toView(Post post) {
        List<Map<String, Object>> admins = post.getCategory().getAdmins().stream()
            .map(AppUser::getUsername)
            .map(name -> Map.<String, Object>of("username", name))
            .toList();
        return Map.of(
            "id", post.getId(),
            "status", post.getStatus().name(),
            "createdBy", post.getCreatedBy(),
            "category", Map.of(
                "code", post.getCategory().getCode(),
                "admins", admins
            )
        );
    }
}
