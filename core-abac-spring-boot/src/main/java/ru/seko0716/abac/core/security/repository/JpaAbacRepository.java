package ru.seko0716.abac.core.security.repository;

import io.github.perplexhub.rsql.QuerySupport;
import io.github.perplexhub.rsql.SortSupport;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;

public interface JpaAbacRepository<T, ID> {
    Slice<T> findAllBy(QuerySupport filter, SortSupport sort, Pageable pageable);
}
