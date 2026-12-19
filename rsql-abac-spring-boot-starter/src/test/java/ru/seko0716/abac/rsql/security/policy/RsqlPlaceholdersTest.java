package ru.seko0716.abac.rsql.security.policy;

import org.junit.jupiter.api.Test;
import ru.seko0716.rsql.inmemory.RSQLInMemoryFilter;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RsqlPlaceholdersTest {

    @Test
    void resolvesUsernameAsQuotedLiteral() {
        assertEquals("createdBy=='alice'", RsqlPlaceholders.resolve("createdBy==${subject.username}", "alice"));
    }

    @Test
    void escapesQuoteAndBackslashSoTheValueStaysOneLiteral() {
        String rsql = RsqlPlaceholders.resolve("createdBy==${subject.username}", "O'Neil");

        assertEquals("createdBy=='O\\'Neil'", rsql);
        assertTrue(RSQLInMemoryFilter.of(rsql).test(Map.of("createdBy", "O'Neil")));
        assertFalse(RSQLInMemoryFilter.of(rsql).test(Map.of("createdBy", "O")));
    }

    @Test
    void escapedBackslashIsMatchedAsLiteral() {
        String rsql = RsqlPlaceholders.resolve("createdBy==${subject.username}", "a\\b");

        assertTrue(RSQLInMemoryFilter.of(rsql).test(Map.of("createdBy", "a\\b")));
    }

    @Test
    void rejectsWildcardsInUsername() {
        assertThrows(IllegalArgumentException.class,
            () -> RsqlPlaceholders.resolve("createdBy==${subject.username}", "*"));
        assertThrows(IllegalArgumentException.class,
            () -> RsqlPlaceholders.resolve("createdBy==${subject.username}", "^admin"));
    }

    @Test
    void rejectsUnknownPlaceholder() {
        assertThrows(IllegalArgumentException.class,
            () -> RsqlPlaceholders.resolve("createdBy==${subject.password}", "alice"));
    }

    @Test
    void rejectsPlaceholderInsideQuotes() {
        assertThrows(IllegalArgumentException.class,
            () -> RsqlPlaceholders.resolve("createdBy=='${subject.username}'", "alice"));
    }

    @Test
    void rejectsMissingUsername() {
        assertThrows(IllegalArgumentException.class,
            () -> RsqlPlaceholders.resolve("createdBy==${subject.username}", null));
    }

    @Test
    void keepsRsqlWithoutPlaceholdersUntouched() {
        assertEquals("groupName=='VIP'", RsqlPlaceholders.resolve("groupName=='VIP'", "alice"));
        assertEquals("code=like='$_'", RsqlPlaceholders.resolve("code=like='$_'", "alice"));
    }

    @Test
    void nullStaysNull() {
        assertNull(RsqlPlaceholders.resolve(null, "alice"));
    }
}
