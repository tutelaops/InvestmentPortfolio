package com.portfolio.data_api;

import com.portfolio.core.Portfolio;
import com.portfolio.exception.InsufficientFundsException;
import com.portfolio.exception.ScreeningFailedException;
import com.portfolio.model.EquityAsset;
import com.portfolio.screening.DebtToMarketCapRule;
import com.portfolio.screening.NonOperatingIncomeRule;
import com.portfolio.screening.ScreeningEngine;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;

public class LivePriceExample {
    public static void main(String[] args) {
        com.portfolio.data_api.LiveMarketDataClient marketClient = new com.portfolio.data_api.LiveMarketDataClient();

        ScreeningEngine engine = new ScreeningEngine();
        engine.addRule(new DebtToMarketCapRule(new BigDecimal("0.30")));
        engine.addRule(new NonOperatingIncomeRule(new BigDecimal("0.05")));

        Portfolio portfolio = new Portfolio("PF-LIVE", "Yaser", new BigDecimal("50000"), engine);

        List<String> symbolsToCheck = List.of("AAPL", "MSFT", "GOOGL");

        for (String symbol : symbolsToCheck) {
            try {
                BigDecimal livePrice = marketClient.fetchLivePrice(symbol);
                System.out.println("Live price for " + symbol + ": " + livePrice);

                EquityAsset stock = new EquityAsset(
                        symbol,
                        symbol + " Inc.",
                        "Technology",
                        BigDecimal.ZERO,
                        livePrice,
                        livePrice,
                        new BigDecimal("500000000000"), // Market Cap
                        new BigDecimal("50000000000"),  // Debt (10% <= 30%)
                        new BigDecimal("1000000000"),   // Non-op income
                        new BigDecimal("100000000000")  // Revenue (1% <= 5%)
                );

                portfolio.buyAsset(stock, new BigDecimal("2"), livePrice);
                System.out.println("Bought 2 shares of " + symbol + " at " + livePrice);

            } catch (IOException | InterruptedException ex) {
                System.out.println("Network error for " + symbol + ": " + ex.getMessage());
            } catch (ScreeningFailedException | InsufficientFundsException | IllegalArgumentException ex) {
                System.out.println("Rejected " + symbol + ": " + ex.getMessage());
            }
        }

        System.out.println("\nRemaining Cash: " + portfolio.getCashBalance());
        System.out.println("Total Portfolio Value: " + portfolio.getTotalPortfolioValue());
    }
}