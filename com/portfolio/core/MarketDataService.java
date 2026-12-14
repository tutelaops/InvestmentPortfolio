package com.portfolio.core;

import com.portfolio.data_api.LiveMarketDataClient;
import com.portfolio.data_api.LiveMarketDataClient.PricePoint;
import com.portfolio.model.Asset;
import com.portfolio.model.MarketType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class MarketDataService {

    public static class QuoteSnapshot {
        private final String symbol;
        private final MarketType market;
        private final BigDecimal currentPrice;
        private final List<PricePoint> lastMonthHistory;
        private final Instant fetchedAt;
        private final boolean fromCache;

        public QuoteSnapshot(
                String symbol,
                MarketType market,
                BigDecimal currentPrice,
                List<PricePoint> lastMonthHistory,
                Instant fetchedAt,
                boolean fromCache
        ) {
            this.symbol = symbol;
            this.market = market;
            this.currentPrice = currentPrice;
            this.lastMonthHistory = lastMonthHistory != null ? lastMonthHistory : List.of();
            this.fetchedAt = fetchedAt;
            this.fromCache = fromCache;
        }

        public String getSymbol() {
            return symbol;
        }

        public MarketType getMarket() {
            return market;
        }

        public BigDecimal getCurrentPrice() {
            return currentPrice;
        }

        public List<PricePoint> getLastMonthHistory() {
            return lastMonthHistory;
        }

        public Instant getFetchedAt() {
            return fetchedAt;
        }

        public boolean isFromCache() {
            return fromCache;
        }
    }

    private final LiveMarketDataClient liveClient;
    private final MarketSessionGuard sessionGuard;
    private final Map<String, QuoteSnapshot> cache = new ConcurrentHashMap<>();

    public MarketDataService(LiveMarketDataClient liveClient, MarketSessionGuard sessionGuard) {
        this.liveClient = liveClient;
        this.sessionGuard = sessionGuard;
    }

    public String getSessionStatus(MarketType market) {
        return sessionGuard != null ? sessionGuard.getStatusText(market) : market.name() + ": Ready";
    }

    public String resolveProviderSymbol(Asset asset) {
        String sym = asset.getSymbol().trim().toUpperCase();
        if (asset.getMarket() == MarketType.EGX) {
            if (!sym.endsWith(".CA") && !sym.endsWith(".EGX")) {
                return sym + ".CA";
            }
        }
        return sym;
    }

    public QuoteSnapshot syncAsset(Asset asset, boolean forceWhenClosed) {
        MarketType market = asset.getMarket();
        String cacheKey = market.name() + ":" + asset.getSymbol().trim().toUpperCase();
        boolean marketOpen = sessionGuard == null || sessionGuard.isMarketOpenNow(market);

        if (!marketOpen && !forceWhenClosed) {
            QuoteSnapshot cached = cache.get(cacheKey);
            if (cached != null) {
                applyPriceToAsset(asset, cached.getCurrentPrice());
                return new QuoteSnapshot(
                        cached.getSymbol(),
                        cached.getMarket(),
                        cached.getCurrentPrice(),
                        cached.getLastMonthHistory(),
                        cached.getFetchedAt(),
                        true
                );
            }
            BigDecimal fallback = getAssetFallbackPrice(asset);
            applyPriceToAsset(asset, fallback);
            return new QuoteSnapshot(asset.getSymbol(), market, fallback, List.of(), Instant.now(), true);
        }

        String providerSymbol = resolveProviderSymbol(asset);
        try {
            List<PricePoint> history = liveClient.fetchPastMonthHistory(providerSymbol);
            BigDecimal latestPrice;
            try {
                latestPrice = liveClient.fetchLivePrice(providerSymbol);
            } catch (Exception liveEx) {
                latestPrice = history.get(history.size() - 1).getPrice();
            }

            applyPriceToAsset(asset, latestPrice);
            QuoteSnapshot fresh = new QuoteSnapshot(
                    asset.getSymbol(),
                    market,
                    latestPrice,
                    history,
                    Instant.now(),
                    false
            );
            cache.put(cacheKey, fresh);
            return fresh;
        } catch (Exception ex) {
            QuoteSnapshot cached = cache.get(cacheKey);
            if (cached != null) {
                applyPriceToAsset(asset, cached.getCurrentPrice());
                return new QuoteSnapshot(
                        cached.getSymbol(),
                        cached.getMarket(),
                        cached.getCurrentPrice(),
                        cached.getLastMonthHistory(),
                        cached.getFetchedAt(),
                        true
                );
            }
            BigDecimal fallback = getAssetFallbackPrice(asset);
            return new QuoteSnapshot(asset.getSymbol(), market, fallback, List.of(), Instant.now(), true);
        }
    }

    private BigDecimal getAssetFallbackPrice(Asset asset) {
        BigDecimal current = asset.getCurrentPrice();
        if (current != null && current.compareTo(BigDecimal.ZERO) > 0) {
            return current;
        }
        BigDecimal avg = asset.getAverageBuyPrice();
        if (avg != null && avg.compareTo(BigDecimal.ZERO) > 0) {
            return avg;
        }
        return BigDecimal.ZERO;
    }

    private void applyPriceToAsset(Asset asset, BigDecimal price) {
        if (price != null && price.compareTo(BigDecimal.ZERO) > 0) {
            asset.updateCurrentPrice(price);
        }
    }
}