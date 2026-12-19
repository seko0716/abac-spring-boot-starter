package ru.seko0716.abac.rsql.security.policy.configuration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import ru.seko0716.abac.core.filter.CachedBodyHttpServletRequestFilter;
import ru.seko0716.abac.core.security.AbacPermissionEvaluator;
import ru.seko0716.abac.core.security.DomainObjectResilver;
import ru.seko0716.abac.core.security.RsqlFilterContextHolder;
import ru.seko0716.abac.core.security.policy.RsqlQuerySupportBuilder;
import ru.seko0716.abac.rsql.security.policy.configuration.SafeAuditorAware;
import ru.seko0716.abac.rsql.security.policy.RsqlAbacProperties;
import ru.seko0716.abac.rsql.security.policy.RsqlPolicyEnforcement;
import ru.seko0716.abac.rsql.security.policy.RsqlPolicyProvider;
import ru.seko0716.abac.rsql.security.policy.filter.RsqlFilterContextCleanupFilter;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RsqlAbacAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(RsqlAbacConfiguration.class));

    @Test
    void registersBeansWhenPolicyFileIsConfigured() throws Exception {
        Path policy = Files.createTempFile("policy", ".yaml");
        Files.writeString(policy, "- name: all\n  condition: \"id==1\"\n");

        runner.withPropertyValues("spring.security.abac.policy-provider.file.path=" + policy.toUri())
            .run(context -> {
                assertThat(context).hasNotFailed();
                assertThat(context).hasSingleBean(RsqlPolicyProvider.class);
                assertThat(context).hasSingleBean(RsqlPolicyEnforcement.class);
                assertThat(context).hasSingleBean(AbacPermissionEvaluator.class);
                assertThat(context).hasSingleBean(DomainObjectResilver.class);
                assertThat(context).hasSingleBean(CachedBodyHttpServletRequestFilter.class);
                assertThat(context).doesNotHaveBean(SafeAuditorAware.class);
                assertThat(context).hasSingleBean(RsqlFilterContextCleanupFilter.class);
                assertThat(context).hasSingleBean(RsqlQuerySupportBuilder.class);
                assertThat(context).hasSingleBean(RsqlAbacProperties.class);
            });
    }

    @Test
    void failsOnRemovedRsqlConditionField() throws Exception {
        Path policy = Files.createTempFile("policy", ".yaml");
        Files.writeString(policy, "- name: legacy\n  condition: \"id==1\"\n  rsqlCondition: \"id==2\"\n");

        runner.withPropertyValues("spring.security.abac.policy-provider.file.path=" + policy.toUri())
            .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void failsOnRemovedExpressionFieldInAccessControl() throws Exception {
        Path policy = Files.createTempFile("policy", ".yaml");
        Files.writeString(policy, "- name: all\n  condition: \"id==1\"\n");

        runner.withPropertyValues(
                "spring.security.abac.policy-provider.file.path=" + policy.toUri(),
                "spring.security.abac.access-control[0].method=GET",
                "spring.security.abac.access-control[0].endpoint=/x",
                "spring.security.abac.access-control[0].expression=hasPermission(request, 'READ')")
            .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void cleanupFilterClearsRsqlContextAfterRequest() throws Exception {
        RsqlFilterContextHolder.setRsqlContext(List.of());
        RsqlFilterContextCleanupFilter filter = new RsqlFilterContextCleanupFilter();

        filter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), new MockFilterChain());

        assertThat(RsqlFilterContextHolder.getRsqlRules()).isEmpty();
    }
}
