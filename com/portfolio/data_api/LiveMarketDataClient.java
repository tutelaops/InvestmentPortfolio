package com.portfolio.data_api;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

public class LiveMarketDataClient {
    private static final String CHART_URL =
            "https://query1.finance.yahoo.com/v8/finance/chart/%s?range=%s&interval=1d";

    private final HttpClient httpClient;

    public static class PricePoint {
        private final LocalDate date;
        private final BigDecimal price;

        public PricePoint(LocalDate date, BigDecimal price) {
            this.date = date;
            this.price = price;
        }

        public LocalDate getDate() {
            return date;
        }

        public BigDecimal getPrice() {
            return price;
        }
    }

    public LiveMarketDataClient() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public BigDecimal fetchLivePrice(String symbol) throws IOException, InterruptedException {
        String json = requestChartJson(symbol, "1d");
        return extractRegularMarketPrice(json, symbol);
    }

    public List<PricePoint> fetchPastMonthHistory(String symbol) throws IOException, InterruptedException {
        String json = requestChartJson(symbol, "1mo");
        List<Long> timestamps = extractLongArray(json, "\"timestamp\":");
        List<BigDecimal> closes = extractClosePrices(json);

        List<PricePoint> points = new ArrayList<>();
        int count = Math.min(timestamps.size(), closes.size());
        ZoneId zone = ZoneId.systemDefault();

        for (int i = 0; i < count; i++) {
            BigDecimal val = closes.get(i);
            if (val != null && val.compareTo(BigDecimal.ZERO) > 0) {
                LocalDate date = Instant.ofEpochSecond(timestamps.get(i)).atZone(zone).toLocalDate();
                points.add(new PricePoint(date, val.setScale(2, RoundingMode.HALF_UP)));
            }
        }

        if (points.isEmpty()) {
            throw new IllegalStateException("No 1-month history points found for symbol: " + symbol);
        }
        return points;
    }

    private String requestChartJson(String symbol, String range) throws IOException, InterruptedException {
        if (symbol == null || symbol.isBlank()) {
            throw new IllegalArgumentException("Symbol must not be blank.");
        }
        String encoded = URLEncoder.encode(symbol.trim().toUpperCase(), StandardCharsets.UTF_8);
        String url = String.format(CHART_URL, encoded, range);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(12))
                .header("User-Agent", "Mozilla/5.0")
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IOException("HTTP " + response.statusCode() + " while fetching " + symbol);
        }
        return response.body();
    }

    private BigDecimal extractRegularMarketPrice(String json, String symbol) {
        String key = "\"regularMarketPrice\":";
        int idx = json.indexOf(key);
        if (idx == -1) {
            throw new IllegalStateException("regularMarketPrice not found for " + symbol);
        }
        int start = idx + key.length();
        while (start < json.length() && Character.isWhitespace(json.charAt(start))) {
            start++;
        }
        int end = start;
        while (end < json.length()) {
            char c = json.charAt(end);
            if (Character.isDigit(c) || c == '.' || c == '-') {
                end++;
            } else {
                break;
            }
        }
        if (start == end) {
            throw new IllegalStateException("Invalid price value for " + symbol);
        }
        return new BigDecimal(json.substring(start, end));
    }

    private List<Long> extractLongArray(String json, String key) {
        List<Long> result = new ArrayList<>();
        int idx = json.indexOf(key);
        if (idx == -1) return result;
        int openBracket = json.indexOf('[', idx);
        int closeBracket = json.indexOf(']', openBracket);
        if (openBracket == -1 || closeBracket == -1) return result;

        String inside = json.substring(openBracket + 1, closeBracket);
        for (String token : inside.split(",")) {
            String t = token.trim();
            if (!t.isEmpty() && !"null".equals(t)) {
                try {
                    result.add(Long.parseLong(t));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return result;
    }

    private List<BigDecimal> extractClosePrices(String json) {
        List<BigDecimal> result = new ArrayList<>();
        String quoteKey = "\"quote\":";
        int quoteIdx = json.indexOf(quoteKey);
        if (quoteIdx == -1) return result;

        String closeKey = "\"close\":";
        int closeIdx = json.indexOf(closeKey, quoteIdx);
        if (closeIdx == -1) return result;

        int openBracket = json.indexOf('[', closeIdx);
        int closeBracket = json.indexOf(']', openBracket);
        if (openBracket == -1 || closeBracket == -1) return result;

        String inside = json.substring(openBracket + 1, closeBracket);
        for (String token : inside.split(",")) {
            String t = token.trim();
            if (t.isEmpty() || "null".equals(t)) {
                result.add(null);
            } else {
                try {
                    result.add(new BigDecimal(t));
                } catch (NumberFormatException ignored) {
                    result.add(null);
                }
            }
        }
        return result;
    }
}