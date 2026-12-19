package ru.seko0716.abac.rsql.security.policy;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads RSQL policies from a YAML list. The location is a file path or a {@code classpath:} / {@code file:} URL.
 * <p>
 * Unknown fields fail the start of the application. This is intentional: for example, the removed
 * {@code rsqlCondition} field must not be ignored silently, because the policy would stop working as expected.
 * All rules are validated when they are loaded.
 */
public class RsqlPolicyProvider {

    private static final TypeReference<List<RsqlPolicyRule>> RULES = new TypeReference<>() {
    };
    private static final ObjectMapper MAPPER = new ObjectMapper(new YAMLFactory())
        .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, true);

    private final String location;
    private final ResourceLoader resourceLoader;
    private List<RsqlPolicyRule> policyRules;

    public RsqlPolicyProvider(File file) {
        this(file.toURI().toString());
    }

    public RsqlPolicyProvider(Path path) {
        this(path.toUri().toString());
    }

    public RsqlPolicyProvider(String location) {
        this(location, new DefaultResourceLoader());
    }

    public RsqlPolicyProvider(String location, ResourceLoader resourceLoader) {
        this.location = location;
        this.resourceLoader = resourceLoader;
    }

    /**
     * @return validated rules; the file is read once and then cached
     * @throws IllegalStateException    if the file can not be read or has unknown fields
     * @throws IllegalArgumentException if a rule has an invalid expression
     */
    public List<RsqlPolicyRule> provide() {
        if (policyRules == null) {
            List<RsqlPolicyRule> rules = read();
            rules.forEach(RsqlPolicyRule::validate);
            policyRules = rules;
        }
        return policyRules;
    }

    private List<RsqlPolicyRule> read() {
        Resource resource = resourceLoader.getResource(resolveLocation());
        try (InputStream in = resource.getInputStream()) {
            List<RsqlPolicyRule> rules = MAPPER.readValue(in, RULES);
            return rules == null ? new ArrayList<>() : rules;
        } catch (IOException e) {
            throw new IllegalStateException(
                "cannot read policy file " + location + ": " + e.getMessage(), e);
        }
    }

    private String resolveLocation() {
        if (location.startsWith("classpath:") || location.startsWith("file:")) {
            return location;
        }
        return "file:" + location;
    }
}
