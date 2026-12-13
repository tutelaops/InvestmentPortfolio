package com.portfolio.screening;

import com.portfolio.model.Asset;
import com.portfolio.model.CommodityFundAsset;

public class PhysicalBackingRule implements ScreeningRule {

    @Override
    public String getRuleName() {
        return "Physical Backing Rule";
    }

    @Override
    public RuleResult evaluate(Asset asset) {
        if (!(asset instanceof CommodityFundAsset fund)) {
            return new RuleResult(true, getRuleName(),
                    "Not applicable to non-commodity fund (" + asset.getSymbol() + ").");
        }

        if (!fund.isPhysicalBacked()) {
            return new RuleResult(false, getRuleName(),
                    "Failed for " + fund.getSymbol() + ": fund is not backed by physical assets.");
        }

        return new RuleResult(true, getRuleName(),
                "Passed for " + fund.getSymbol() + ": fund is physically backed.");
    }
}