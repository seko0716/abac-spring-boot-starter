package ru.seko0716.abac.blog.service;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import io.github.perplexhub.rsql.QuerySupport;
import io.github.perplexhub.rsql.SortSupport;
import ru.seko0716.abac.blog.domain.Category;
import ru.seko0716.abac.blog.domain.Post;
import ru.seko0716.abac.blog.domain.PostStatus;
import ru.seko0716.abac.blog.repository.CategoryRepository;
import ru.seko0716.abac.blog.repository.PostRepository;

@Service
@RequiredArgsConstructor
public class PostService {

    private final PostRepository posts;
    private final CategoryRepository categories;

    @Transactional(readOnly = true)
    public Slice<Post> list(QuerySupport filter, SortSupport sort, int page, int size) {
        return posts.findAllBy(filter, sort, Pageable.ofSize(size).withPage(page));
    }

    @Transactional(readOnly = true)
    public Post get(Long id) {
        return posts.findById(id).orElseThrow(() -> new EntityNotFoundException("post " + id));
    }

    /**
     * A new post is always a draft. The author is the current user, set by auditing.
     */
    @Transactional
    public Post create(String title, String content, String categoryCode) {
        Category category = categories.findByCode(categoryCode)
            .orElseThrow(() -> new EntityNotFoundException("category " + categoryCode));
        return posts.save(new Post(null, title, content, PostStatus.DRAFT, category));
    }

    @Transactional
    public Post update(Long id, String title, String content) {
        Post post = get(id);
        post.setTitle(title);
        post.setContent(content);
        return post;
    }

    /**
     * Moves a post from DRAFT to PUBLISHED. The policy has already checked that the caller administers the category.
     */
    @Transactional
    public Post publish(Long id) {
        Post post = get(id);
        if (post.getStatus() != PostStatus.DRAFT) {
            throw new IllegalStateException("only a draft can be published, post " + id + " is " + post.getStatus());
        }
        post.setStatus(PostStatus.PUBLISHED);
        return post;
    }
}
