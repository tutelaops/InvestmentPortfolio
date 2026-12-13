package com.portfolio.screening;

import com.portfolio.model.Asset;
import com.portfolio.model.EquityAsset;
import java.math.BigDecimal;
import java.math.RoundingMode;

public class NonOperatingIncomeRule implements ScreeningRule {
    private final BigDecimal maxRatio;   // Maximum %5

    public NonOperatingIncomeRule(BigDecimal maxRatio) {
        if (maxRatio == null || maxRatio.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Max ratio must be >= 0.");
        }
        this.maxRatio = maxRatio;
    }

    @Override
    public String getRuleName() {
        return "Non-Operating Income Rule";
    }

    @Override
    public RuleResult evaluate(Asset asset) {
        if (!(asset instanceof EquityAsset equity)) {
            return new RuleResult(true, getRuleName(),
                    "Not applicable to non-equity asset (" + asset.getSymbol() + ").");
        }

        if (equity.getTotalRevenue().compareTo(BigDecimal.ZERO) <= 0) {
            return new RuleResult(false, getRuleName(),
                    "Total revenue is zero or invalid for " + equity.getSymbol() + ".");
        }

        BigDecimal ratio = equity.getNonOperationIncome()
                .divide(equity.getTotalRevenue(), 4, RoundingMode.HALF_UP);

        if (ratio.compareTo(maxRatio) > 0) {
            return new RuleResult(false, getRuleName(),
                    String.format("Failed for %s: non-operating income ratio %.2f%% exceeds max %.2f%%.",
                            equity.getSymbol(),
                            ratio.multiply(BigDecimal.valueOf(100)),
                            maxRatio.multiply(BigDecimal.valueOf(100))));
        }

        return new RuleResult(true, getRuleName(),
                String.format("Passed for %s: non-operating income ratio is %.2f%% (max %.2f%%).",
                        equity.getSymbol(),
                        ratio.multiply(BigDecimal.valueOf(100)),
                        maxRatio.multiply(BigDecimal.valueOf(100))));
    }
}
