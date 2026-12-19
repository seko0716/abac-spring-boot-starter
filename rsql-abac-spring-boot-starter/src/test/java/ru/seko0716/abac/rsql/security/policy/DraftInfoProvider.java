package ru.seko0716.abac.rsql.security.policy;

import jakarta.servlet.ServletInputStream;
import org.springframework.stereotype.Component;
import ru.seko0716.abac.core.security.provider.EntityAbacInfoProvider;

import java.io.Serializable;
import java.util.Map;

/**
 * Loads a draft for the policy check: the draft with id 1 is in category {@code news}, every other id in {@code sport}.
 */
@Component
class DraftInfoProvider implements EntityAbacInfoProvider {

    @Override
    public Object provide(ServletInputStream inputStream) {
        throw new UnsupportedOperationException("drafts are checked by id or by query parameters here");
    }

    @Override
    public Object provide(Serializable targetId) {
        String category = "1".equals(String.valueOf(targetId)) ? "news" : "sport";
        return Map.of("id", targetId, "status", "DRAFT", "category", category);
    }

    @Override
    public String entity() {
        return "Draft";
    }
}
