package com.portfolio.core;

import com.portfolio.exception.AssetNotFoundException;
import com.portfolio.exception.InsufficientFundsException;
import com.portfolio.exception.ScreeningFailedException;
import com.portfolio.model.Asset;
import com.portfolio.screening.RuleResult;
import com.portfolio.screening.ScreeningEngine;
import com.portfolio.screening.ScreeningReport;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class Portfolio {
    private final String portfolioId;
    private final String ownerName;
    private final ScreeningEngine screeningEngine;
    private final Map<String, Asset> assets = new LinkedHashMap<>();
    private final List<Transaction> transactions = new ArrayList<>();
    private BigDecimal cashBalance;

    public Portfolio(String portfolioId, String ownerName,
                    BigDecimal initialCash, ScreeningEngine screeningEngine) {
        this.portfolioId = Objects.requireNonNull(portfolioId, "Portfolio ID must not be null.");
        this.ownerName = Objects.requireNonNull(ownerName, "Owner name must not be null.");
        this.screeningEngine = Objects.requireNonNull(screeningEngine, "ScreeningEngine must not be null.");

        if (initialCash == null || initialCash.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Initial cash must be >= 0.");
        }
        this.cashBalance = initialCash;

        if (initialCash.compareTo(BigDecimal.ZERO) > 0) {
            transactions.add(new Transaction(
                    TransactionType.Deposit, "CASH", initialCash, BigDecimal.ONE));
        }
    }


    // Depositing a new cash balance into the wallet
    public void depositCash(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Deposit amount must be greater than zero.");
        }
        this.cashBalance = this.cashBalance.add(amount);
        transactions.add(new Transaction(
                TransactionType.Deposit, "CASH", amount, BigDecimal.ONE));
    }


    // Purchasing an asset: Inspecting the asset -> Verifying cash availability -> Deducting the cash -> Updating the asset record -> Recording the transaction
    public ScreeningReport buyAsset(Asset incomingAsset, BigDecimal quantity, BigDecimal pricePerUnit) {
        Objects.requireNonNull(incomingAsset, "Asset must not be null.");
        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Buy quantity must be greater than zero.");
        }
        if (pricePerUnit == null || pricePerUnit.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Buy price must be greater than zero.");
        }

        // 1. Passing the asset to the inspection rules engine
        ScreeningReport report = screeningEngine.screen(incomingAsset);
        if (!report.isAllPassed()) {
            String reasons = report.getFailedRules().stream()
                    .map(RuleResult::getReason)
                    .reduce((a, b) -> a + " | " + b)
                    .orElse("Screening rules failed.");
            throw new ScreeningFailedException("Buy rejected for " + incomingAsset.getSymbol() + ": " + reasons);
        }

        // 2. Verifying cash availability
        BigDecimal totalCost = quantity.multiply(pricePerUnit);
        if (this.cashBalance.compareTo(totalCost) < 0) {
            throw new InsufficientFundsException(
                    String.format("Insufficient cash: required %s, available %s.",
                            totalCost, this.cashBalance));
        }

        // 3. Deducting the amount from the cash balance and updating or adding the asset
        this.cashBalance = this.cashBalance.subtract(totalCost);
        String key = incomingAsset.getSymbol().toUpperCase();

        Asset existing = this.assets.get(key);
        if (existing != null) {
            existing.addQuantity(quantity, pricePerUnit);
        } else {
            incomingAsset.updateCurrentPrice(pricePerUnit);
            // If the asset is new and the quantity processed through it differs, we adjust its quantity and price precisely.
            if (incomingAsset.getQuantity().compareTo(quantity) != 0) {
                incomingAsset.reduceQuantity(incomingAsset.getQuantity());
                incomingAsset.addQuantity(quantity, pricePerUnit);
            }
            this.assets.put(key, incomingAsset);
        }

        // 4. Recording the transaction in the historical log
        transactions.add(new Transaction(
                TransactionType.Buy, incomingAsset.getSymbol(), quantity, pricePerUnit));

        return report;
    }


    // Selling a quantity of an asset currently in the portfolio
    public void sellAsset(String symbol, BigDecimal quantity, BigDecimal sellPricePerUnit) {
        if (symbol == null || symbol.isBlank()) {
            throw new IllegalArgumentException("Symbol must not be empty.");
        }
        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Sell quantity must be greater than zero.");
        }
        if (sellPricePerUnit == null || sellPricePerUnit.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Sell price must be greater than zero.");
        }

        String key = symbol.trim().toUpperCase();
        Asset targetAsset = this.assets.get(key);
        if (targetAsset == null) {
            throw new AssetNotFoundException("Asset not found in portfolio: " + symbol);
        }

        // Verify that the quantity intended for sale does not exceed the quantity owned.
        targetAsset.reduceQuantity(quantity);
        targetAsset.updateCurrentPrice(sellPricePerUnit);

        BigDecimal proceeds = quantity.multiply(sellPricePerUnit);
        this.cashBalance = this.cashBalance.add(proceeds);

        // If the quantity becomes zero, we remove the asset from the list of active assets.
        if (targetAsset.getQuantity().compareTo(BigDecimal.ZERO) == 0) {
            this.assets.remove(key);
        }

        transactions.add(new Transaction(
                TransactionType.Sell, targetAsset.getSymbol(), quantity, sellPricePerUnit));
    }

    // Total portfolio value = Cash balance + sum of the market value of all assets (Polymorphism)
    public BigDecimal getTotalPortfolioValue() {
        BigDecimal assetsValue = BigDecimal.ZERO;
        for (Asset asset : assets.values()) {
            assetsValue = assetsValue.add(asset.getCurrentMarketValue());
        }
        return this.cashBalance.add(assetsValue);
    }

    public BigDecimal getCashBalance() {
        return cashBalance;
    }

    public String getPortfolioId() {
        return portfolioId;
    }

    public String getOwnerName() {
        return ownerName;
    }

    // Return an unmodifiable copy to protect the internal state of the portfolio
    public List<Asset> getAssets() {
        return Collections.unmodifiableList(new ArrayList<>(assets.values()));
    }

    public List<Transaction> getTransactions() {
        return Collections.unmodifiableList(transactions);
    }


    public ScreeningEngine getScreeningEngine() {
        // TODO Auto-generated method stub
        throw new UnsupportedOperationException("Unimplemented method 'getScreeningEngine'");
    }
}
