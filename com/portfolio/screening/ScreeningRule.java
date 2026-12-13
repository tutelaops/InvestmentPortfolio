package com.portfolio.screening;

import com.portfolio.model.Asset;

public interface ScreeningRule {
    String getRuleName();
    RuleResult evaluate(Asset asset);
}
