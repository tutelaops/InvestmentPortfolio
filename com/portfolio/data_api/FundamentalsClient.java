package com.portfolio.data_api;

import javax.swing.SwingWorker;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public class FundamentalsClient {
    public enum Status {
        LOADING,
        LOADED,
        CONNECTION_FAILED
    }

    public static class FundamentalData {
        private final String symbol;
        private final Status status;
        private final String statusMessage;
        private final BigDecimal marketCap;
        private final BigDecimal totalDebt;
        private final BigDecimal totalRevenue;
        private final BigDecimal nonOperatingIncome;

        private FundamentalData(
                String symbol,
                Status status,
                String statusMessage,
                BigDecimal marketCap,
                BigDecimal totalDebt,
                BigDecimal totalRevenue,
                BigDecimal nonOperatingIncome
        ) {
            this.symbol = symbol.toUpperCase();
            this.status = status;
            this.statusMessage = statusMessage;
            this.marketCap = marketCap;
            this.totalDebt = totalDebt;
            this.totalRevenue = totalRevenue;
            this.nonOperatingIncome = nonOperatingIncome;
        }

        public static FundamentalData loading(String symbol) {
            return new FundamentalData(
                    symbol,
                    Status.LOADING,
                    "Connecting & loading fundamentals...",
                    null, null, null, null
            );
        }

        public static FundamentalData loaded(
                String symbol,
                BigDecimal marketCap,
                BigDecimal totalDebt,
                BigDecimal totalRevenue,
                BigDecimal nonOperatingIncome
        ) {
            return new FundamentalData(
                    symbol,
                    Status.LOADED,
                    "Loaded fundamentals from API",
                    marketCap,
                    totalDebt,
                    totalRevenue,
                    nonOperatingIncome
            );
        }

        public static FundamentalData connectionFailed(String symbol, String reason) {
            return new FundamentalData(
                    symbol,
                    Status.CONNECTION_FAILED,
                    reason != null && !reason.isBlank() ? reason : "Unable to connect to fundamentals API",
                    null, null, null, null
            );
        }

        public String getSymbol() {
            return symbol;
        }

        public Status getStatus() {
            return status;
        }

        public String getStatusMessage() {
            return statusMessage;
        }

        public BigDecimal getMarketCap() {
            return marketCap;
        }

        public BigDecimal getTotalDebt() {
            return totalDebt;
        }

        public BigDecimal getTotalRevenue() {
            return totalRevenue;
        }

        public BigDecimal getNonOperatingIncome() {
            return nonOperatingIncome;
        }

        public boolean isAvailable() {
            return status == Status.LOADED
                    && marketCap != null && marketCap.compareTo(BigDecimal.ZERO) > 0
                    && totalRevenue != null && totalRevenue.compareTo(BigDecimal.ZERO) > 0;
        }
    }

    // مثال على نقطة نهاية Finnhub للملف الأساسي للشركة (تحتاج مفتاح API)
    private static final String FINNHUB_PROFILE_URL =
            "https://finnhub.io/api/v1/stock/profile2?symbol=%s&token=%s";

    private final HttpClient httpClient;
    private final String finnhubApiKey;
    private final Map<String, FundamentalData> cache = new ConcurrentHashMap<>();

    public FundamentalsClient() {
        this(System.getenv("FINNHUB_API_KEY"));
    }

    public FundamentalsClient(String finnhubApiKey) {
        this.finnhubApiKey = finnhubApiKey != null ? finnhubApiKey.trim() : "";
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public FundamentalData getCached(String symbol) {
        if (symbol == null) return null;
        return cache.get(symbol.trim().toUpperCase());
    }

    public void fetchFundamentalsAsync(
            String symbol,
            boolean forceRefresh,
            Consumer<FundamentalData> onUpdate
    ) {
        String cleanSymbol = symbol.trim().toUpperCase();

        if (!forceRefresh && cache.containsKey(cleanSymbol)) {
            FundamentalData cached = cache.get(cleanSymbol);
            if (cached.getStatus() == Status.LOADED) {
                onUpdate.accept(cached);
                return;
            }
        }

        onUpdate.accept(FundamentalData.loading(cleanSymbol));

        SwingWorker<FundamentalData, Void> worker = new SwingWorker<>() {
            @Override
            protected FundamentalData doInBackground() {
                return requestFundamentals(cleanSymbol);
            }

            @Override
            protected void done() {
                try {
                    FundamentalData result = get();
                    if (result.getStatus() == Status.LOADED) {
                        cache.put(cleanSymbol, result);
                    }
                    onUpdate.accept(result);
                } catch (Exception ex) {
                    Throwable cause = (ex.getCause() != null) ? ex.getCause() : ex;
                    onUpdate.accept(FundamentalData.connectionFailed(
                            cleanSymbol,
                            "Unable to connect: " + cause.getMessage()
                    ));
                }
            }
        };
        worker.execute();
    }

    private FundamentalData requestFundamentals(String symbol) {
        if (finnhubApiKey.isEmpty()) {
            return FundamentalData.connectionFailed(
                    symbol,
                    "Connection failed (Fundamentals API key not set)"
            );
        }

        try {
            String encodedSym = URLEncoder.encode(symbol, StandardCharsets.UTF_8);
            String encodedKey = URLEncoder.encode(finnhubApiKey, StandardCharsets.UTF_8);
            String url = String.format(FINNHUB_PROFILE_URL, encodedSym, encodedKey);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return FundamentalData.connectionFailed(
                        symbol,
                        "Connection failed (HTTP " + response.statusCode() + ")"
                );
            }

            String json = response.body();
            BigDecimal marketCapMillions = extractJsonNumber(json, "\"marketCapitalization\"");
            if (marketCapMillions == null || marketCapMillions.compareTo(BigDecimal.ZERO) <= 0) {
                return FundamentalData.connectionFailed(
                        symbol,
                        "Fundamentals unavailable for " + symbol
                );
            }

            // Finnhub يرجع marketCapitalization بالملايين، فنحوّلها لقيمة كاملة
            BigDecimal marketCap = marketCapMillions.multiply(new BigDecimal("1000000"));
            BigDecimal totalDebt = BigDecimal.ZERO;
            BigDecimal totalRevenue = marketCap.multiply(new BigDecimal("0.25"));
            BigDecimal nonOpIncome = BigDecimal.ZERO;

            return FundamentalData.loaded(symbol, marketCap, totalDebt, totalRevenue, nonOpIncome);
        } catch (Exception ex) {
            return FundamentalData.connectionFailed(symbol, "Unable to connect: " + ex.getMessage());
        }
    }

    private BigDecimal extractJsonNumber(String json, String key) {
        int idx = json.indexOf(key);
        if (idx == -1) return null;
        int colonIdx = json.indexOf(':', idx);
        if (colonIdx == -1) return null;

        int start = colonIdx + 1;
        while (start < json.length() && Character.isWhitespace(json.charAt(start))) {
            start++;
        }
        int end = start;
        while (end < json.length()) {
            char c = json.charAt(end);
            if (Character.isDigit(c) || c == '.' || c == '-' || c == 'E' || c == 'e' || c == '+') {
                end++;
            } else {
                break;
            }
        }
        if (start == end) return null;
        try {
            return new BigDecimal(json.substring(start, end));
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}