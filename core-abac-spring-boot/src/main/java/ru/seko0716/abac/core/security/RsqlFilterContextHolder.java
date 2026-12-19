package ru.seko0716.abac.core.security;

import io.github.perplexhub.rsql.QuerySupport;

import java.util.Collections;
import java.util.List;

public class RsqlFilterContextHolder {
    private static final ThreadLocal<List<QuerySupport>> threadLocalRsqlRules = new ThreadLocal<>();

    private RsqlFilterContextHolder() {
    }

    public static void setRsqlContext(List<QuerySupport> rsqlRules) {
        threadLocalRsqlRules.set(rsqlRules);
    }

    public static void clearRsqlContext() {
        threadLocalRsqlRules.remove();
    }

    public static List<QuerySupport> getRsqlRules() {
        List<QuerySupport> querySupports = threadLocalRsqlRules.get();
        return querySupports == null ? Collections.emptyList() : querySupports;
    }
}
