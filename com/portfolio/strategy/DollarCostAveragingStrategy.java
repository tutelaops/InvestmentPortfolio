package com.portfolio.strategy;

import com.portfolio.core.Portfolio;
import com.portfolio.model.Asset;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class DollarCostAveragingStrategy implements InvestmentStrategy {
    private final Map<String, BigDecimal> targetWeights;

    public DollarCostAveragingStrategy(Map<String, BigDecimal> targetWeights) {
        Objects.requireNonNull(targetWeights, "Target weights must not be null.");
        if (targetWeights.isEmpty()) {
            throw new IllegalArgumentException("Target weights must not be empty.");
        }

        BigDecimal sum = BigDecimal.ZERO;
        Map<String, BigDecimal>  normalized = new LinkedHashMap<>();

        for (Map.Entry<String, BigDecimal> entry : targetWeights.entrySet()) {
            String key = entry.getKey().trim().toUpperCase();
            BigDecimal weight = entry.getValue();
            if (weight == null || weight.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Weight for " + key + " must be > 0.");
            }
            sum = sum.add(weight);
            normalized.put(key, weight);
        }

        // السماح بهامش تقريب بسيط جداً (0.001) حول 1.00
        if (sum.subtract(BigDecimal.ONE).abs().compareTo(new BigDecimal("0.001")) > 0) {
            throw new IllegalArgumentException("Target weights must sum to 1.00 (100%), got: " + sum);
        }

        this.targetWeights = Collections.unmodifiableMap(normalized);
    }

    @Override
    public String getStrategyName() {
        return "Dollar-Cost Averaging (DCA) Strategy";
    }

    @Override
    public List<TradeOrder> generateOrders(Portfolio portfolio, BigDecimal budget) {
        Objects.requireNonNull(portfolio, "Portfolio must not be null.");
        if (budget == null || budget.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Budget must be greater than zero.");
        }

        Map<String, Asset> ownedBySymbol = new LinkedHashMap<>();
        for (Asset asset : portfolio.getAssets()) {
            ownedBySymbol.put(asset.getSymbol().toUpperCase(), asset);
        }

        List<TradeOrder> orders = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> entry : targetWeights.entrySet()) {
            String symbol = entry.getKey();
            BigDecimal weight = entry.getValue();
            BigDecimal allocated = budget.multiply(weight).setScale(2, RoundingMode.HALF_UP);

            Asset existingAsset = ownedBySymbol.get(symbol);
            BigDecimal price = (existingAsset != null && existingAsset.getCurrentPrice().compareTo(BigDecimal.ZERO) > 0)
                    ? existingAsset.getCurrentPrice()
                    : BigDecimal.ONE;

            orders.add(new TradeOrder(symbol, allocated, price));
        }

        return Collections.unmodifiableList(orders);
    }
}