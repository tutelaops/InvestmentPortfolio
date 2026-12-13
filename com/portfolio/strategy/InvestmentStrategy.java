package com.portfolio.strategy;

import com.portfolio.core.Portfolio;
import java.math.BigDecimal;
import java.util.List;

public interface InvestmentStrategy {
    String getStrategyName();
    List<TradeOrder> generateOrders(Portfolio portfolio, BigDecimal budget);
}