package com.portfolio.strategy;

import java.math.BigDecimal;
import java.util.Objects;

public final class TradeOrder {
    private final String symbol;
    private final BigDecimal allocatedBudget;
    private final BigDecimal estimatedPrice;

    public TradeOrder(String symbol, BigDecimal allocatedBudget, BigDecimal estimatedPrice) {
        this.symbol = Objects.requireNonNull(symbol, "Symbol must not be null.");
        if (allocatedBudget == null || allocatedBudget.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Allocated budget must be >= 0.");
        }
        if (estimatedPrice == null || estimatedPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Estimated price must be > 0.");
        }
        this.allocatedBudget = allocatedBudget;
        this.estimatedPrice = estimatedPrice;
    }

    public String getSymbol() {
        return symbol;
    }

    public BigDecimal getAllocatedBudget() {
        return allocatedBudget;
    }

    public BigDecimal getEstimatedPrice() {
        return estimatedPrice;
    }

    @Override
    public String toString() {
        return String.format("Order -> Symbol: %s | Budget: %s | Price: %s",
                symbol, allocatedBudget, estimatedPrice);
    }
}