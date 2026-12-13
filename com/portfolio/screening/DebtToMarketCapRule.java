package com.portfolio.screening;

import com.portfolio.model.Asset;
import com.portfolio.model.EquityAsset;
import java.math.BigDecimal;
import java.math.RoundingMode;

public class DebtToMarketCapRule implements ScreeningRule {
    private final BigDecimal maxRatio;  // Maximum %30

    public DebtToMarketCapRule(BigDecimal maxRatio) {
        if (maxRatio == null || maxRatio.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Max ratio must be >= 0.");
        }
        this.maxRatio = maxRatio;
    }

    @Override
    public String getRuleName() {
        return "Dept to Market Cap Rule";
    }

    @Override
    public RuleResult evaluate(Asset asset) {
        if (!(asset instanceof EquityAsset equity)) {
            return new RuleResult(true, getRuleName(),
                    "Not applicable to non-equity asset (" + asset.getSymbol() + ").");
        }

        if (equity.getMarketCap().compareTo(BigDecimal.ZERO) <= 0) {
            return new RuleResult(false, getRuleName(),
                    "Market cap is zero or invalid for " + equity.getSymbol() + ".");
        }

        BigDecimal ratio = equity.getTotalDebt()
                .divide(equity.getMarketCap(), 4, RoundingMode.HALF_UP);

        if (ratio.compareTo(maxRatio) > 0) {
            return new RuleResult(false, getRuleName(),
                    String.format("Failed for %s: debt/marketCap ratio %.2f%% exceeds max %.2f%%.",
                            equity.getSymbol(),
                            ratio.multiply(BigDecimal.valueOf(100)),
                            maxRatio.multiply(BigDecimal.valueOf(100))));
        }

        return new RuleResult(true, getRuleName(),
                String.format("Passed for %s: debt/marketCap ratio is %.2f%% (max %.2f%%).",
                        equity.getSymbol(),
                        ratio.multiply(BigDecimal.valueOf(100)),
                        maxRatio.multiply(BigDecimal.valueOf(100))));
    }
}
