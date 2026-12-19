package ru.seko0716.abac.rsql.security.policy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RsqlPolicyProviderTest {

    @TempDir
    Path tempDir;

    @Test
    void readsRulesFromYamlFile() throws IOException {
        Path file = write("""
            - name: "Authors edit own posts"
              description: "author can edit own posts"
              target: "subject.roles=='WRITER';action=='UPDATE_POST'"
              condition: "createdBy==${subject.username}"
            - name: "Public posts"
              description: "everyone reads published posts"
              condition: "status=='PUBLISHED'"
            """);

        List<RsqlPolicyRule> rules = new RsqlPolicyProvider(file).provide();

        assertEquals(2, rules.size());
        RsqlPolicyRule first = rules.get(0);
        assertEquals("Authors edit own posts", first.getName());
        assertEquals("subject.roles=='WRITER';action=='UPDATE_POST'", first.getTarget());
        assertEquals("createdBy==${subject.username}", first.getCondition());
        assertNull(rules.get(1).getTarget());
    }

    @Test
    void cachesRulesAfterFirstRead() throws IOException {
        Path file = write("- name: a\n  condition: \"id==1\"\n");
        RsqlPolicyProvider provider = new RsqlPolicyProvider(file);

        List<RsqlPolicyRule> first = provider.provide();
        assertSame(first, provider.provide());
    }

    @Test
    void rejectsLegacyRsqlConditionField() throws IOException {
        Path file = write("""
            - name: legacy
              condition: "id==1"
              rsqlCondition: "code!=FIRST_TP"
            """);

        IllegalStateException e = assertThrows(IllegalStateException.class,
            () -> new RsqlPolicyProvider(file).provide());
        assertTrue(e.getMessage().contains("rsqlCondition"), e.getMessage());
    }

    @Test
    void rejectsUnknownField() throws IOException {
        Path file = write("- name: x\n  condition: \"id==1\"\n  expression: \"true\"\n");

        assertThrows(IllegalStateException.class, () -> new RsqlPolicyProvider(file).provide());
    }

    @Test
    void failsFastOnInvalidRsql() throws IOException {
        Path file = write("- name: broken\n  condition: \"status=='PUBLISHED\"\n");

        assertThrows(IllegalArgumentException.class, () -> new RsqlPolicyProvider(file).provide());
    }

    @Test
    void failsOnMissingFile() {
        Path missing = tempDir.resolve("missing.yaml");

        assertThrows(IllegalStateException.class, () -> new RsqlPolicyProvider(missing).provide());
    }

    @Test
    void readsClasspathResource() {
        List<RsqlPolicyRule> rules = new RsqlPolicyProvider("classpath:rsql-policy-test.yaml").provide();

        assertEquals(1, rules.size());
        assertEquals("classpath rule", rules.get(0).getName());
    }

    private Path write(String yaml) throws IOException {
        Path file = tempDir.resolve("policy.yaml");
        Files.writeString(file, yaml);
        return file;
    }
}
