package ru.seko0716.abac.core.security.policy;

import io.github.perplexhub.rsql.QuerySupport;
import io.github.perplexhub.rsql.SortSupport;

import java.util.Collections;
import java.util.Map;

public class RsqlQuerySupportBuilder {
    public static final char LIKE = '$';

    public QuerySupport buildQuerySupport(String filter, Map<String, String> propertyMap) {
        if (filter == null) {
            filter = "";
        }
        if (propertyMap == null) {
            propertyMap = Collections.emptyMap();
        }
        return QuerySupport.builder()
            .rsqlQuery(filter)
            .likeEscapeCharacter(LIKE)
            .propertyPathMapper(propertyMap)
            .build();
    }

    public SortSupport buildSortSupport(String sort, Map<String, String> propertyMap) {
        if (sort == null) {
            sort = "";
        }
        if (propertyMap == null) {
            propertyMap = Collections.emptyMap();
        }
        return SortSupport.builder().sortQuery(sort).propertyPathMapper(propertyMap).build();
    }
}
