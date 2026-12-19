package ru.seko0716.abac.core.security.policy;

import io.github.perplexhub.rsql.QuerySupport;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.expression.EvaluationException;
import ru.seko0716.abac.core.security.PolicyProvider;
import ru.seko0716.abac.core.security.RsqlFilterContextHolder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

@Slf4j
@RequiredArgsConstructor
public class BasePolicyEnforcement implements PolicyEnforcement {
    private final PolicyProvider policyProvider;
    private final RsqlQuerySupportBuilder rsqlQuerySupportBuilder;

    @Override
    public boolean check(Subject subject, Object resource, Object action, Object environment) {
        List<PolicyRule> allRules = policyProvider.provide();
        SecurityAccessContext ctx = new SecurityAccessContext(subject, resource, action, environment);
        List<PolicyRule> matchedRules = filterRules(allRules, ctx);
        List<QuerySupport> rsqlRules = collectRsqlRules(matchedRules, ctx);
        RsqlFilterContextHolder.setRsqlContext(rsqlRules);
        return checkRules(matchedRules, ctx);
    }

    protected List<PolicyRule> filterRules(List<PolicyRule> allRules, SecurityAccessContext ctx) {
        ArrayList<PolicyRule> matchedRules = new ArrayList<>();
        for (PolicyRule rule : allRules) {
            try {
                if (Boolean.TRUE.equals(rule.checkTarget(ctx))) {
                    matchedRules.add(rule);
                }
            } catch (EvaluationException e) {
                log.info("an error occurred while evaluating the rule", e);
            }
        }
        return matchedRules;
    }

    protected boolean checkRules(List<PolicyRule> matchedRules, SecurityAccessContext ctx) {
        for (PolicyRule rule : matchedRules) {
            try {
                if (Boolean.TRUE.equals(rule.checkCondition(ctx))) {
                    return true;
                }
            } catch (EvaluationException e) {
                log.info("an error occurred while evaluating the rule", e);
            }
        }
        return false;
    }

    protected List<QuerySupport> collectRsqlRules(List<PolicyRule> matchedRules, SecurityAccessContext ctx) {
        return matchedRules.stream()
            .filter(rule -> rule.checkCondition(ctx))
            .map(PolicyRule::getRsqlCondition)
            .filter(Objects::nonNull)
            .map(filter -> rsqlQuerySupportBuilder.buildQuerySupport(filter, Collections.emptyMap()))
            .toList();
    }

}
