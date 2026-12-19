package ru.seko0716.abac.rsql.security.policy;

import org.junit.jupiter.api.Test;
import ru.seko0716.rsql.inmemory.RSQLInMemoryFilter;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RsqlQueryParamPlaceholdersTest {

    @Test
    void resolvesQueryParamAsQuotedLiteral() {
        assertEquals("category.code=='news'",
            RsqlPlaceholders.resolve("category.code==${param.category}", "alice", Map.of("category", "news")));
    }

    @Test
    void escapesQuoteInParamValue() {
        String rsql = RsqlPlaceholders.resolve("category.code==${param.category}", "alice",
            Map.of("category", "O'Neil"));

        assertTrue(RSQLInMemoryFilter.of(rsql).test(Map.of("category", Map.of("code", "O'Neil"))));
    }

    @Test
    void rejectsWildcardsInParamValue() {
        assertThrows(IllegalArgumentException.class, () -> RsqlPlaceholders.resolve(
            "category.code==${param.category}", "alice", Map.of("category", "*")));
        assertThrows(IllegalArgumentException.class, () -> RsqlPlaceholders.resolve(
            "category.code==${param.category}", "alice", Map.of("category", "^news")));
    }

    @Test
    void missingParamIsAnError() {
        assertThrows(IllegalArgumentException.class, () -> RsqlPlaceholders.resolve(
            "category.code==${param.category}", "alice", Map.of()));
    }

    @Test
    void rejectsQuotedParamPlaceholder() {
        assertThrows(IllegalArgumentException.class, () -> RsqlPlaceholders.resolve(
            "category.code=='${param.category}'", "alice", Map.of("category", "news")));
    }

    @Test
    void usernameStillWorksWithParams() {
        assertEquals("createdBy=='alice';category.code=='news'",
            RsqlPlaceholders.resolve("createdBy==${subject.username};category.code==${param.category}",
                "alice", Map.of("category", "news")));
    }
}
