package com.portfolio.screening;

import com.portfolio.model.Asset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class ScreeningEngine {
    private final List<ScreeningRule> rules = new ArrayList<>();

    public void addRule(ScreeningRule rule) {
        rules.add(Objects.requireNonNull(rule, "ScreeningRule must not be null."));
    }

    public List<ScreeningRule> getRules() {
        return Collections.unmodifiableList(rules);
    }

    public ScreeningReport screen(Asset asset) {
        Objects.requireNonNull(asset, "Asset must not be null.");
        List<RuleResult> results = new ArrayList<>();
        for (ScreeningRule rule : rules) {
            results.add(rule.evaluate(asset));
        }
        return new ScreeningReport(asset, results);
    }
}
