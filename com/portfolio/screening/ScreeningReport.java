package com.portfolio.screening;

import com.portfolio.model.Asset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ScreeningReport {
    private final Asset asset;
    private final List<RuleResult> results;

    public ScreeningReport(Asset asset, List<RuleResult> results) {
        this.asset = asset;
        this.results = Collections.unmodifiableList(new ArrayList<>(results));
    }

    public Asset getAsset() {
        return asset;
    }

    public List<RuleResult> getResults() {
        return results;
    }

    public boolean isAllPassed() {
        for (RuleResult result : results) {
            if (!result.isPassed()) {
                return false;
            }
        }
        return true;
    }

    public List<RuleResult> getFailedRules() {
        List<RuleResult> failed = new ArrayList<>();
        for (RuleResult result : results) {
            if (!result.isPassed()) {
                failed.add(result);
            }
        }
        return Collections.unmodifiableList(failed);
    }
}
