package ru.seko0716.abac.core.security.repository;

import io.github.perplexhub.rsql.QuerySupport;
import io.github.perplexhub.rsql.RSQLJPASupport;
import io.github.perplexhub.rsql.SortSupport;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.support.JpaEntityInformation;
import org.springframework.data.jpa.repository.support.SimpleJpaRepository;
import ru.seko0716.abac.core.security.RsqlFilterContextHolder;

import java.io.Serializable;
import java.util.*;


public class JpaAbacRepositoryImpl<T, ID extends Serializable> extends SimpleJpaRepository<T, ID>
    implements JpaAbacRepository<T, ID> {
    public JpaAbacRepositoryImpl(JpaEntityInformation<T, ?> entityInformation, EntityManager entityManager) {
        super(entityInformation, entityManager);
    }

    public JpaAbacRepositoryImpl(Class<T> domainClass, EntityManager entityManager) {
        super(domainClass, entityManager);
    }

    @Override
    public Slice<T> findAllBy(QuerySupport filter, SortSupport sort, Pageable pageable) {
        if (pageable.getSort() != Sort.unsorted()) {
            throw new IllegalArgumentException("Sort is not supported. use rsql sort specification.");
        }
        Specification<T> specification = toSpecification(filter, sort);
        List<Specification<T>> securityFilters = getSecurityFilters(filter.getPropertyPathMapper());
        Specification<T> secureSpecification = specification.and(Specification.anyOf(securityFilters));
        return findAllBy(secureSpecification, pageable);
    }

    private Slice<T> findAllBy(Specification<T> secureSpecification, Pageable pageable) {
        long offset = pageable.getOffset();
        int pageSize = pageable.getPageSize();
        long longExtraSize = (long) pageSize + 1L;
        if ((int) longExtraSize != longExtraSize) {
            throw new ArithmeticException("integer overflow");
        }
        int extraSize = (int) longExtraSize;
        TypedQuery<T> query = getQuery(secureSpecification, Sort.unsorted());
        query.setFirstResult((int) offset);
        query.setMaxResults(pageSize);

        List<T> resultList = query.getResultList();
        boolean hasNext = resultList.size() == extraSize;
        if (hasNext) {
            resultList = resultList.subList(0, pageSize);
        }
        return new SliceImpl<>(resultList, pageable, hasNext);
    }

    private Specification<T> toSpecification(QuerySupport filter, SortSupport sort) {
        Specification<T> filterSpec = RSQLJPASupport.toSpecification(filter);
        Specification<T> sortSpec = RSQLJPASupport.toSort(sort);
        return filterSpec.and(sortSpec);
    }

    private List<Specification<T>> getSecurityFilters(Map<String, String> propertyPathMapper) {
        return RsqlFilterContextHolder.getRsqlRules().stream().filter(Objects::nonNull).map(qs -> {
            Map<String, String> aggregateMap = new HashMap<>();
            aggregateMap.putAll(Objects.requireNonNullElse(qs.getPropertyPathMapper(), Collections.emptyMap()));
            aggregateMap.putAll(Objects.requireNonNullElse(propertyPathMapper, Collections.emptyMap()));
            qs.setPropertyPathMapper(aggregateMap);
            return toSpecification(qs);
        }).toList();
    }

    private Specification<T> toSpecification(QuerySupport qs) {
        return RSQLJPASupport.toSpecification(qs);
    }

}
