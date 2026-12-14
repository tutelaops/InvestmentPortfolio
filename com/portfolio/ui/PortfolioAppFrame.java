package com.portfolio.ui;

import com.portfolio.core.Portfolio;
import com.portfolio.core.Transaction;
import com.portfolio.data_api.FundamentalsClient;
import com.portfolio.data_api.FundamentalsClient.FundamentalData;
import com.portfolio.data_api.LiveMarketDataClient;
import com.portfolio.data_api.LiveMarketDataClient.PricePoint;
import com.portfolio.exception.InsufficientFundsException;
import com.portfolio.exception.ScreeningFailedException;
import com.portfolio.model.Asset;
import com.portfolio.model.CommodityFundAsset;
import com.portfolio.model.EquityAsset;
import com.portfolio.screening.DebtToMarketCapRule;
import com.portfolio.screening.NonOperatingIncomeRule;
import com.portfolio.screening.PhysicalBackingRule;
import com.portfolio.screening.ScreeningEngine;
import com.portfolio.strategy.DollarCostAveragingStrategy;
import com.portfolio.strategy.InvestmentStrategy;
import com.portfolio.strategy.TradeOrder;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class PortfolioAppFrame extends JFrame {
    private static final Color BG_DARK = new Color(15, 23, 42);
    private static final Color PANEL_DARK = new Color(30, 41, 59);
    private static final Color INPUT_DARK = new Color(15, 23, 42);
    private static final Color BORDER_SUBTLE = new Color(51, 65, 85);
    private static final Color TEXT_PRIMARY = new Color(248, 250, 252);
    private static final Color TEXT_MUTED = new Color(148, 163, 184);
    private static final Color ACCENT_BLUE = new Color(56, 189, 248);
    private static final Color SIGNAL_BULL = new Color(16, 185, 129);
    private static final Color SIGNAL_BEAR = new Color(239, 68, 68);
    private static final Color SIGNAL_WARN = new Color(245, 158, 11);

    private static final Color TAB_ACTIVE_BG = new Color(226, 232, 240);
    private static final Color TAB_ACTIVE_FG = new Color(15, 23, 42);

    private static final ZoneId CAIRO_ZONE = ZoneId.of("Africa/Cairo");
    private static final LocalTime EGX_OPEN = LocalTime.of(10, 0);
    private static final LocalTime EGX_CLOSE = LocalTime.of(14, 30);

    private static final BigDecimal BASE_GOLD_FUND_EGP = new BigDecimal("18.50");
    private static final BigDecimal BASE_GOLD_OZ_USD = new BigDecimal("2650.00");

    private static final List<String> DEFAULT_SYMBOLS = List.of(
            "COMI.CA", "ETEL.CA", "ORAS.CA", "SWDY.CA", "TMGH.CA",
            "GOLD_FUND", "EGX30_FUND",
            "AAPL", "MSFT", "NVDA", "GOOGL", "AMZN", "GC=F", "SI=F", "CL=F"
    );

    private final Portfolio portfolio;
    private final LiveMarketDataClient marketDataClient = new LiveMarketDataClient();
    private final FundamentalsClient fundamentalsClient = new FundamentalsClient();
    private final Map<String, BigDecimal> latestPrices = new LinkedHashMap<>();

    private final JLabel cashLabel = new JLabel();
    private final JLabel investedLabel = new JLabel();
    private final JLabel totalValueLabel = new JLabel();
    private final JLabel signalSummaryLabel = new JLabel("Loading 1M Signal...");
    private final JLabel fundamentalsStatusLabel = new JLabel("Connecting & loading fundamentals...");

    private final JComboBox<String> assetSelector = new JComboBox<>(new String[]{
            "COMI.CA [EQUITY - CIB Egypt]",
            "ETEL.CA [EQUITY - Telecom Egypt]",
            "ORAS.CA [EQUITY - Orascom Construction]",
            "SWDY.CA [EQUITY - Elsewedy Electric]",
            "TMGH.CA [EQUITY - Talaat Moustafa]",
            "GOLD_FUND [COMMODITY_FUND - Egypt Gold Investment Fund]",
            "EGX30_FUND [EQUITY - Egypt Index Fund]",
            "AAPL [EQUITY - Apple Inc.]",
            "MSFT [EQUITY - Microsoft Corp.]",
            "NVDA [EQUITY - NVIDIA Corp.]",
            "GOOGL [EQUITY - Alphabet Inc.]",
            "AMZN [EQUITY - Amazon.com Inc.]",
            "GC=F [COMMODITY_FUND - Gold Futures]",
            "SI=F [COMMODITY_FUND - Silver Futures]",
            "CL=F [COMMODITY_FUND - Crude Oil Futures]"
    });
    private final JTextField qtyField = new JTextField("5", 6);
    private final JTextField priceField = new JTextField("0.00", 9);
    private final JTextField customSymbolField = new JTextField("", 8);
    private final JButton syncApiBtn = createStyledButton("Sync Symbol", ACCENT_BLUE, BG_DARK);
    private final JButton syncAllBtn = createStyledButton("Sync All", PANEL_DARK, TEXT_PRIMARY);
    private final JButton buyBtn = createStyledButton("Buy", SIGNAL_BULL, BG_DARK);
    private final JButton sellBtn = createStyledButton("Sell", SIGNAL_BEAR, TEXT_PRIMARY);
    private final JTextField addCashField = new JTextField("10000", 8);
    private final JButton addCashBtn = createStyledButton("Add Cash", SIGNAL_BULL, BG_DARK);
    private final JButton clearLogBtn = createStyledButton("Clear Log", PANEL_DARK, TEXT_PRIMARY);

    private final DefaultTableModel holdingsModel = new DefaultTableModel(
            new Object[]{"Symbol", "Type", "Qty", "Avg Price", "Current Price", "Market Value", "Unrealized PnL", "1M Signal"}, 0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    private final DefaultTableModel txModel = new DefaultTableModel(
            new Object[]{"Type", "Symbol", "Qty", "Price", "Total Value", "Raw Record"}, 0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    private final JTable holdingsTable = createStyledTable(holdingsModel);
    private final MonthlySignalChartPanel signalChartPanel = new MonthlySignalChartPanel();

    private final JTextField dcaBudgetField = new JTextField("10000", 10);
    private final JTextField dcaWeightsField = new JTextField("COMI.CA=0.40, ETEL.CA=0.30, GOLD_FUND=0.30", 34);
    private List<TradeOrder> lastGeneratedOrders = new ArrayList<>();

    private final JTextArea logArea = new JTextArea(6, 70);
    private final List<JLabel> tabHeaderLabels = new ArrayList<>();

    public PortfolioAppFrame() {
        super("Investment Portfolio & Strategy Studio");
        this.portfolio = createInitialPortfolio();

        priceField.setEditable(false);
        priceField.setBackground(new Color(22, 33, 52));
        priceField.setForeground(ACCENT_BLUE);

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1260, 800);
        setLocationRelativeTo(null);
        getContentPane().setBackground(BG_DARK);
        setLayout(new BorderLayout(10, 10));
        ((JComponent) getContentPane()).setBorder(new EmptyBorder(10, 10, 10, 10));

        add(buildTopSummaryBar(), BorderLayout.NORTH);
        add(buildMainTabs(), BorderLayout.CENTER);
        add(buildBottomLogPanel(), BorderLayout.SOUTH);

        assetSelector.addActionListener(e -> {
            customSymbolField.setText("");
            onSelectedAssetChanged(false);
        });

        holdingsTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int row = holdingsTable.getSelectedRow();
                if (row >= 0) {
                    String sym = holdingsModel.getValueAt(row, 0).toString();
                    customSymbolField.setText(sym);
                    onSelectedAssetChanged(false);
                }
            }
        });

        refreshAll();
        loadInitialMarketDataAsync();
    }

    private Portfolio createInitialPortfolio() {
        ScreeningEngine engine = new ScreeningEngine();
        engine.addRule(new DebtToMarketCapRule(new BigDecimal("0.30")));
        engine.addRule(new NonOperatingIncomeRule(new BigDecimal("0.05")));
        engine.addRule(new PhysicalBackingRule());
        return new Portfolio("PF-01", "Yaser", new BigDecimal("100000"), engine);
    }

    private String getActiveSymbol() {
        String custom = customSymbolField.getText().trim().toUpperCase();
        if (!custom.isEmpty()) {
            return custom;
        }
        String selected = (String) assetSelector.getSelectedItem();
        if (selected == null) return "COMI.CA";
        int spaceIdx = selected.indexOf(' ');
        return (spaceIdx > 0 ? selected.substring(0, spaceIdx) : selected).trim().toUpperCase();
    }

    private boolean isEgyptianMarketSymbol(String symbol) {
        String s = symbol.trim().toUpperCase();
        return s.endsWith(".CA") || s.endsWith(".EGX") || s.startsWith("EGX");
    }

    private boolean isFundSymbol(String symbol) {
        String s = symbol.trim().toUpperCase();
        return s.endsWith("_FUND") || s.contains("FUND");
    }

    private boolean isCommoditySymbol(String symbol) {
        String s = symbol.toUpperCase();
        return s.endsWith("=F") || s.contains("GLD") || s.contains("SLV")
                || s.contains("GOLD") || s.contains("OIL") || s.contains("FUND");
    }

    private boolean isEgyptTradingHoursNow() {
        ZonedDateTime nowCairo = ZonedDateTime.now(CAIRO_ZONE);
        DayOfWeek day = nowCairo.getDayOfWeek();
        boolean isWorkDay = day != DayOfWeek.FRIDAY && day != DayOfWeek.SATURDAY;
        if (!isWorkDay) {
            return false;
        }
        LocalTime nowTime = nowCairo.toLocalTime();
        return !nowTime.isBefore(EGX_OPEN) && !nowTime.isAfter(EGX_CLOSE);
    }

    private String getEgyptSessionBanner() {
        ZonedDateTime nowCairo = ZonedDateTime.now(CAIRO_ZONE);
        String status = isEgyptTradingHoursNow() ? "OPEN" : "CLOSED";
        return "EGX " + status + " (" + nowCairo.toLocalTime().withNano(0) + " Cairo)";
    }

    private BigDecimal fetchGoldFundPriceAutomatic() {
        try {
            BigDecimal goldOz = marketDataClient.fetchLivePrice("GC=F");
            if (goldOz != null && goldOz.compareTo(BigDecimal.ZERO) > 0 && BASE_GOLD_OZ_USD.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal ratio = goldOz.divide(BASE_GOLD_OZ_USD, 6, RoundingMode.HALF_UP);
                BigDecimal autoNav = BASE_GOLD_FUND_EGP.multiply(ratio).setScale(2, RoundingMode.HALF_UP);
                if (autoNav.compareTo(BigDecimal.ZERO) > 0) {
                    return autoNav;
                }
            }
        } catch (Exception ignored) {
        }

        BigDecimal cached = latestPrices.get("GOLD_FUND");
        if (cached != null && cached.compareTo(BigDecimal.ZERO) > 0) {
            return cached.setScale(2, RoundingMode.HALF_UP);
        }
        return BASE_GOLD_FUND_EGP;
    }

    private Asset createAssetInstance(String symbol, BigDecimal livePrice) throws IllegalStateException {
        BigDecimal price = (livePrice != null && livePrice.compareTo(BigDecimal.ZERO) > 0)
                ? livePrice.setScale(2, RoundingMode.HALF_UP)
                : new BigDecimal("100.00");

        if (isCommoditySymbol(symbol)) {
            return new CommodityFundAsset(
                    symbol,
                    symbol + " Commodity / Investment Fund",
                    isEgyptianMarketSymbol(symbol) || isFundSymbol(symbol) ? "Egypt Funds" : "Commodities",
                    true,
                    BigDecimal.ZERO,
                    price,
                    price
            );
        }

        BigDecimal fallbackMarketCap = new BigDecimal("1000000000");
        BigDecimal fallbackRevenue = new BigDecimal("100000000");

        FundamentalData f = fundamentalsClient.getCached(symbol);
        if (f == null || f.getStatus() == FundamentalsClient.Status.LOADING) {
            appendLog("[FUNDAMENTALS FALLBACK] Using positive baseline fundamentals for " + symbol + " while loading.");
            return new EquityAsset(
                    symbol,
                    symbol + " Equity",
                    isEgyptianMarketSymbol(symbol) ? "EGX Equities" : "Equities",
                    BigDecimal.ZERO,
                    price,
                    price,
                    fallbackMarketCap,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    fallbackRevenue
            );
        }
        if (f.getStatus() == FundamentalsClient.Status.CONNECTION_FAILED || !f.isAvailable()) {
            appendLog("[FUNDAMENTALS FALLBACK] Using positive baseline fundamentals for " + symbol + ": " + f.getStatusMessage());
            return new EquityAsset(
                    symbol,
                    symbol + " Equity",
                    isEgyptianMarketSymbol(symbol) ? "EGX Equities" : "Equities",
                    BigDecimal.ZERO,
                    price,
                    price,
                    fallbackMarketCap,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    fallbackRevenue
            );
        }

        BigDecimal mCap = (f.getMarketCap() != null && f.getMarketCap().compareTo(BigDecimal.ZERO) > 0)
                ? f.getMarketCap() : fallbackMarketCap;
        BigDecimal rev = (f.getTotalRevenue() != null && f.getTotalRevenue().compareTo(BigDecimal.ZERO) > 0)
                ? f.getTotalRevenue() : fallbackRevenue;
        BigDecimal debt = f.getTotalDebt() != null ? f.getTotalDebt() : BigDecimal.ZERO;
        BigDecimal nonOp = f.getNonOperatingIncome() != null ? f.getNonOperatingIncome() : BigDecimal.ZERO;

        return new EquityAsset(
                symbol,
                symbol + " Equity",
                isEgyptianMarketSymbol(symbol) ? "EGX Equities" : "Equities",
                BigDecimal.ZERO,
                price,
                price,
                mCap,
                debt,
                nonOp,
                rev
        );
    }

    private void applyFundamentalUpdate(String sym, FundamentalData data, boolean logUpdates) {
        if (data == null) return;
        switch (data.getStatus()) {
            case LOADING -> {
                fundamentalsStatusLabel.setForeground(SIGNAL_WARN);
                fundamentalsStatusLabel.setText(sym + ": " + data.getStatusMessage());
                if (logUpdates) {
                    appendLog("[FUNDAMENTALS LOADING] " + sym + " -> " + data.getStatusMessage());
                }
            }
            case LOADED -> {
                fundamentalsStatusLabel.setForeground(SIGNAL_BULL);
                fundamentalsStatusLabel.setText(sym + ": " + data.getStatusMessage()
                        + " | MCap=" + data.getMarketCap()
                        + " | Debt=" + data.getTotalDebt());
                if (logUpdates) {
                    appendLog("[FUNDAMENTALS LOADED] " + sym
                            + " | MarketCap=" + data.getMarketCap()
                            + " | TotalDebt=" + data.getTotalDebt()
                            + " | TotalRevenue=" + data.getTotalRevenue()
                            + " | NonOpIncome=" + data.getNonOperatingIncome());
                }
            }
            case CONNECTION_FAILED -> {
                fundamentalsStatusLabel.setForeground(SIGNAL_WARN);
                fundamentalsStatusLabel.setText(sym + ": Fundamentals N/A (Fallback active)");
                if (logUpdates) {
                    appendLog("[FUNDAMENTALS FALLBACK] " + sym + " -> " + data.getStatusMessage());
                }
            }
        }
    }

    private void loadInitialMarketDataAsync() {
        appendLog("[API SYNC] Fetching live prices for default assets... | " + getEgyptSessionBanner());
        syncApiBtn.setEnabled(false);
        syncAllBtn.setEnabled(false);

        SwingWorker<Map<String, BigDecimal>, Void> worker = new SwingWorker<>() {
            @Override
            protected Map<String, BigDecimal> doInBackground() {
                Map<String, BigDecimal> prices = new LinkedHashMap<>();
                for (String sym : DEFAULT_SYMBOLS) {
                    if ("GOLD_FUND".equalsIgnoreCase(sym)) {
                        prices.put(sym, fetchGoldFundPriceAutomatic());
                        continue;
                    }
                    if (isFundSymbol(sym)) {
                        continue;
                    }
                    if (isEgyptianMarketSymbol(sym) && !isEgyptTradingHoursNow()) {
                        continue;
                    }
                    try {
                        BigDecimal p = marketDataClient.fetchLivePrice(sym);
                        prices.put(sym, p);
                    } catch (Exception ignored) {
                    }
                }
                return prices;
            }

            @Override
            protected void done() {
                syncApiBtn.setEnabled(true);
                syncAllBtn.setEnabled(true);
                try {
                    Map<String, BigDecimal> fetched = get();
                    latestPrices.putAll(fetched);
                    onSelectedAssetChanged(false);
                    refreshAll();
                    appendLog("[API SYNC OK] Loaded prices for " + fetched.size() + " symbols. | " + getEgyptSessionBanner());
                } catch (Exception ex) {
                    appendLog("[API SYNC ERROR] " + ex.getMessage());
                }
            }
        };
        worker.execute();
    }

    private void handleSyncAllPortfolioPrices() {
        List<String> symbols = new ArrayList<>(DEFAULT_SYMBOLS);
        for (Asset held : portfolio.getAssets()) {
            String s = held.getSymbol().toUpperCase();
            if (!symbols.contains(s)) {
                symbols.add(s);
            }
        }

        syncAllBtn.setEnabled(false);
        appendLog("[SYNC ALL] Refreshing live prices... | " + getEgyptSessionBanner());

        SwingWorker<Map<String, BigDecimal>, Void> worker = new SwingWorker<>() {
            @Override
            protected Map<String, BigDecimal> doInBackground() {
                Map<String, BigDecimal> latest = new LinkedHashMap<>();
                for (String sym : symbols) {
                    if ("GOLD_FUND".equalsIgnoreCase(sym)) {
                        latest.put(sym, fetchGoldFundPriceAutomatic());
                        continue;
                    }
                    if (isFundSymbol(sym)) {
                        continue;
                    }
                    if (isEgyptianMarketSymbol(sym) && !isEgyptTradingHoursNow()) {
                        continue;
                    }
                    try {
                        latest.put(sym, marketDataClient.fetchLivePrice(sym));
                    } catch (Exception ignored) {
                    }
                }
                return latest;
            }

            @Override
            protected void done() {
                syncAllBtn.setEnabled(true);
                try {
                    Map<String, BigDecimal> latest = get();
                    latestPrices.putAll(latest);
                    for (Map.Entry<String, BigDecimal> e : latest.entrySet()) {
                        for (Asset held : portfolio.getAssets()) {
                            if (held.getSymbol().equalsIgnoreCase(e.getKey())) {
                                held.updateCurrentPrice(e.getValue().setScale(2, RoundingMode.HALF_UP));
                            }
                        }
                    }
                    onSelectedAssetChanged(false);
                    refreshAll();
                    appendLog("[SYNC ALL OK] Updated " + latest.size() + " symbols. | " + getEgyptSessionBanner());
                } catch (Exception ex) {
                    appendLog("[SYNC ALL ERROR] " + ex.getMessage());
                }
            }
        };
        worker.execute();
    }

    private void onSelectedAssetChanged(boolean forceRefreshFundamentals) {
        String sym = getActiveSymbol();
        BigDecimal cachedPrice = latestPrices.get(sym);
        if (cachedPrice != null && cachedPrice.compareTo(BigDecimal.ZERO) > 0) {
            priceField.setText(cachedPrice.setScale(2, RoundingMode.HALF_UP).toPlainString());
        } else {
            priceField.setText("0.00");
        }

        if (isFundSymbol(sym)) {
            fundamentalsStatusLabel.setForeground(ACCENT_BLUE);
            fundamentalsStatusLabel.setText(sym + ": Egypt Mutual/Gold Fund (Automatic NAV / PhysicalBackingRule)");
        } else if (isCommoditySymbol(sym)) {
            fundamentalsStatusLabel.setForeground(ACCENT_BLUE);
            fundamentalsStatusLabel.setText(sym + ": Commodity Fund (PhysicalBackingRule)");
        } else {
            fundamentalsClient.fetchFundamentalsAsync(sym, forceRefreshFundamentals,
                    data -> applyFundamentalUpdate(sym, data, forceRefreshFundamentals));
        }

        loadSignalChartForSymbol(sym);
    }

    private void handleSyncApiForCurrentSymbol() {
        String sym = getActiveSymbol();
        syncApiBtn.setEnabled(false);

        if ("GOLD_FUND".equalsIgnoreCase(sym)) {
            appendLog("[FUND AUTO SYNC] Calculating automatic NAV for " + sym + "...");
            SwingWorker<BigDecimal, Void> fundWorker = new SwingWorker<>() {
                @Override
                protected BigDecimal doInBackground() {
                    return fetchGoldFundPriceAutomatic();
                }

                @Override
                protected void done() {
                    syncApiBtn.setEnabled(true);
                    BigDecimal autoPrice = BASE_GOLD_FUND_EGP;
                    try {
                        autoPrice = get();
                    } catch (Exception ignored) {
                    }
                    latestPrices.put(sym, autoPrice);
                    priceField.setText(autoPrice.setScale(2, RoundingMode.HALF_UP).toPlainString());
                    for (Asset held : portfolio.getAssets()) {
                        if (held.getSymbol().equalsIgnoreCase(sym)) {
                            held.updateCurrentPrice(autoPrice);
                        }
                    }
                    signalSummaryLabel.setText(sym + " -> Auto NAV");
                    refreshAll();
                    appendLog("[FUND AUTO SYNC OK] " + sym + " Auto Price = " + autoPrice);
                }
            };
            fundWorker.execute();
            return;
        }

        if (isFundSymbol(sym)) {
            BigDecimal cached = latestPrices.get(sym);
            BigDecimal fallbackFundPrice = (cached != null && cached.compareTo(BigDecimal.ZERO) > 0)
                    ? cached.setScale(2, RoundingMode.HALF_UP)
                    : new BigDecimal("100.00");
            latestPrices.put(sym, fallbackFundPrice);
            priceField.setText(fallbackFundPrice.toPlainString());
            appendLog("[FUND AUTO] " + sym + " Price = " + fallbackFundPrice);
            syncApiBtn.setEnabled(true);
            return;
        }

        if (isEgyptianMarketSymbol(sym) && !isEgyptTradingHoursNow()) {
            BigDecimal cachedPrice = latestPrices.get(sym);
            if (cachedPrice != null && cachedPrice.compareTo(BigDecimal.ZERO) > 0) {
                priceField.setText(cachedPrice.setScale(2, RoundingMode.HALF_UP).toPlainString());
                appendLog("[EGX CLOSED - CACHED] " + sym + " outside 10:00-14:30 Sun-Thu Cairo. Cached=" + cachedPrice);
            } else {
                appendLog("[EGX CLOSED] " + sym + " outside 10:00-14:30 Sun-Thu Cairo (" + getEgyptSessionBanner() + ").");
            }
            syncApiBtn.setEnabled(true);
            return;
        }

        appendLog("[API FETCH] Fetching live price & 1-month chart for " + sym + "... | " + getEgyptSessionBanner());

        if (!isCommoditySymbol(sym)) {
            fundamentalsClient.fetchFundamentalsAsync(sym, true,
                    data -> applyFundamentalUpdate(sym, data, true));
        }

        SwingWorker<List<PricePoint>, Void> worker = new SwingWorker<>() {
            private BigDecimal latestPrice;

            @Override
            protected List<PricePoint> doInBackground() throws Exception {
                try {
                    latestPrice = marketDataClient.fetchLivePrice(sym);
                } catch (Exception ignored) {
                    latestPrice = null;
                }
                return marketDataClient.fetchPastMonthHistory(sym);
            }

            @Override
            protected void done() {
                syncApiBtn.setEnabled(true);
                try {
                    List<PricePoint> history = get();
                    BigDecimal lastHistoryClose = (history != null && !history.isEmpty())
                            ? history.get(history.size() - 1).getPrice().setScale(2, RoundingMode.HALF_UP)
                            : null;
                    BigDecimal liveScaled = (latestPrice != null && latestPrice.compareTo(BigDecimal.ZERO) > 0)
                            ? latestPrice.setScale(2, RoundingMode.HALF_UP)
                            : null;

                    BigDecimal finalPrice;
                    if (isEgyptianMarketSymbol(sym) && lastHistoryClose != null && lastHistoryClose.compareTo(BigDecimal.ZERO) > 0) {
                        finalPrice = lastHistoryClose;
                    } else if (liveScaled != null) {
                        finalPrice = liveScaled;
                    } else if (lastHistoryClose != null) {
                        finalPrice = lastHistoryClose;
                    } else {
                        throw new IllegalStateException("No valid price available for " + sym);
                    }

                    latestPrices.put(sym, finalPrice);
                    priceField.setText(finalPrice.toPlainString());

                    for (Asset held : portfolio.getAssets()) {
                        if (held.getSymbol().equalsIgnoreCase(sym)) {
                            held.updateCurrentPrice(finalPrice);
                        }
                    }

                    String sig = signalChartPanel.setSeries(sym, history);
                    signalSummaryLabel.setText(sym + " -> " + sig);
                    refreshAll();
                    appendLog("[API FETCH OK] " + sym
                            + " | Price = " + finalPrice
                            + " (Live=" + liveScaled + ", 1MClose=" + lastHistoryClose + ")"
                            + " | 1M Signal = " + sig);
                } catch (Exception ex) {
                    Throwable cause = (ex.getCause() != null) ? ex.getCause() : ex;
                    appendLog("[API FETCH FAILED] " + sym + " -> " + cause.getMessage());
                }
            }
        };
        worker.execute();
    }

    private void loadSignalChartForSymbol(String sym) {
        if (isFundSymbol(sym) || (isEgyptianMarketSymbol(sym) && !isEgyptTradingHoursNow())) {
            signalSummaryLabel.setText(sym + " -> " + getEgyptSessionBanner());
            return;
        }

        SwingWorker<List<PricePoint>, Void> worker = new SwingWorker<>() {
            @Override
            protected List<PricePoint> doInBackground() throws Exception {
                return marketDataClient.fetchPastMonthHistory(sym);
            }

            @Override
            protected void done() {
                try {
                    List<PricePoint> history = get();
                    String sig = signalChartPanel.setSeries(sym, history);
                    signalSummaryLabel.setText(sym + " -> " + sig);
                    refreshAll();
                } catch (Exception ex) {
                    signalSummaryLabel.setText(sym + " -> Signal Unavailable");
                }
            }
        };
        worker.execute();
    }

    private JPanel buildTopSummaryBar() {
        JPanel bar = new JPanel(new GridLayout(1, 3, 12, 0));
        bar.setOpaque(false);
        bar.add(createMetricCard("Cash Balance", cashLabel, ACCENT_BLUE));
        bar.add(createMetricCard("Invested Value", investedLabel, TEXT_PRIMARY));
        bar.add(createMetricCard("Total Portfolio Value", totalValueLabel, SIGNAL_BULL));
        return bar;
    }

    private JPanel createMetricCard(String title, JLabel valueLabel, Color accent) {
        JPanel card = new JPanel(new BorderLayout(4, 4));
        card.setBackground(PANEL_DARK);
        card.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_SUBTLE, 1, true),
                new EmptyBorder(10, 14, 10, 14)
        ));
        JLabel titleLbl = new JLabel(title);
        titleLbl.setForeground(TEXT_MUTED);
        titleLbl.setFont(new Font("SansSerif", Font.PLAIN, 12));

        valueLabel.setForeground(accent);
        valueLabel.setFont(new Font("SansSerif", Font.BOLD, 17));

        card.add(titleLbl, BorderLayout.NORTH);
        card.add(valueLabel, BorderLayout.CENTER);
        return card;
    }

    private JTabbedPane buildMainTabs() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.setBackground(BG_DARK);
        tabs.setBorder(new LineBorder(BORDER_SUBTLE, 1));

        tabs.addTab("Portfolio & Trading", buildTradingTab());
        tabs.addTab("DCA Strategy", buildStrategyTab());
        tabs.addTab("Transactions", buildTransactionsTab());

        String[] titles = {"Portfolio & Trading", "DCA Strategy", "Transactions"};
        for (int i = 0; i < titles.length; i++) {
            JLabel lbl = new JLabel(titles[i]);
            lbl.setOpaque(true);
            lbl.setFont(new Font("SansSerif", Font.BOLD, 12));
            lbl.setBorder(new EmptyBorder(6, 12, 6, 12));
            tabHeaderLabels.add(lbl);
            tabs.setTabComponentAt(i, lbl);
        }

        updateTabHeaderStyles(0);
        tabs.addChangeListener(e -> updateTabHeaderStyles(tabs.getSelectedIndex()));
        return tabs;
    }

    private void updateTabHeaderStyles(int selectedIndex) {
        for (int i = 0; i < tabHeaderLabels.size(); i++) {
            JLabel lbl = tabHeaderLabels.get(i);
            if (i == selectedIndex) {
                lbl.setBackground(TAB_ACTIVE_BG);
                lbl.setForeground(TAB_ACTIVE_FG);
            } else {
                lbl.setBackground(PANEL_DARK);
                lbl.setForeground(TEXT_PRIMARY);
            }
        }
    }

    private JPanel buildTradingTab() {
        JPanel tab = new JPanel(new BorderLayout(10, 10));
        tab.setBackground(BG_DARK);
        tab.setBorder(new EmptyBorder(10, 6, 6, 6));

        styleInput(assetSelector);
        styleInput(qtyField);
        styleInput(priceField);
        styleInput(customSymbolField);
        styleInput(addCashField);

        buyBtn.addActionListener(e -> handleBuy());
        sellBtn.addActionListener(e -> handleSell());
        syncApiBtn.addActionListener(e -> handleSyncApiForCurrentSymbol());
        syncAllBtn.addActionListener(e -> handleSyncAllPortfolioPrices());
        addCashBtn.addActionListener(e -> handleAddCash());
        clearLogBtn.addActionListener(e -> logArea.setText(""));

        JPanel controlsRow1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 7, 6));
        controlsRow1.setBackground(PANEL_DARK);
        controlsRow1.add(createMutedLabel("Asset:"));
        controlsRow1.add(assetSelector);
        controlsRow1.add(createMutedLabel("Custom:"));
        controlsRow1.add(customSymbolField);
        controlsRow1.add(createMutedLabel("Qty:"));
        controlsRow1.add(qtyField);
        controlsRow1.add(createMutedLabel("Price:"));
        controlsRow1.add(priceField);
        controlsRow1.add(syncApiBtn);
        controlsRow1.add(syncAllBtn);
        controlsRow1.add(buyBtn);
        controlsRow1.add(sellBtn);

        JPanel controlsRow2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        controlsRow2.setBackground(PANEL_DARK);
        controlsRow2.add(createMutedLabel("Deposit Cash:"));
        controlsRow2.add(addCashField);
        controlsRow2.add(addCashBtn);
        controlsRow2.add(Box.createHorizontalStrut(14));
        controlsRow2.add(createMutedLabel("Signal:"));
        signalSummaryLabel.setForeground(ACCENT_BLUE);
        signalSummaryLabel.setFont(new Font("SansSerif", Font.BOLD, 12));
        controlsRow2.add(signalSummaryLabel);
        controlsRow2.add(Box.createHorizontalStrut(14));
        controlsRow2.add(createMutedLabel("Fundamentals:"));
        fundamentalsStatusLabel.setFont(new Font("SansSerif", Font.BOLD, 12));
        controlsRow2.add(fundamentalsStatusLabel);
        controlsRow2.add(Box.createHorizontalStrut(14));
        controlsRow2.add(clearLogBtn);

        JPanel topControls = new JPanel(new GridLayout(2, 1, 0, 4));
        topControls.setBackground(BG_DARK);
        topControls.add(controlsRow1);
        topControls.add(controlsRow2);

        holdingsTable.getColumnModel().getColumn(7).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                          boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                c.setBackground(isSelected ? new Color(30, 58, 138) : PANEL_DARK);
                String sig = value != null ? value.toString() : "";
                if (sig.contains("BUY")) {
                    c.setForeground(SIGNAL_BULL);
                } else if (sig.contains("SELL")) {
                    c.setForeground(SIGNAL_BEAR);
                } else {
                    c.setForeground(SIGNAL_WARN);
                }
                setFont(getFont().deriveFont(Font.BOLD));
                return c;
            }
        });

        JSplitPane centerSplit = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                createDarkScrollPane(holdingsTable),
                buildSignalChartSection()
        );
        centerSplit.setResizeWeight(0.50);
        centerSplit.setBackground(BG_DARK);
        centerSplit.setBorder(null);

        tab.add(topControls, BorderLayout.NORTH);
        tab.add(centerSplit, BorderLayout.CENTER);
        return tab;
    }

    private JPanel buildSignalChartSection() {
        JPanel section = new JPanel(new BorderLayout(4, 4));
        section.setBackground(PANEL_DARK);
        section.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_SUBTLE, 1, true),
                new EmptyBorder(6, 8, 6, 8)
        ));

        JLabel title = new JLabel("1-Month Price & Signal Indicator (X: Date over Past Month | Y: Price)");
        title.setForeground(ACCENT_BLUE);
        title.setFont(new Font("SansSerif", Font.BOLD, 12));

        section.add(title, BorderLayout.NORTH);
        section.add(signalChartPanel, BorderLayout.CENTER);
        return section;
    }

    private JPanel buildStrategyTab() {
        JPanel tab = new JPanel(new BorderLayout(12, 12));
        tab.setBackground(BG_DARK);
        tab.setBorder(new EmptyBorder(14, 14, 14, 14));

        styleInput(dcaBudgetField);
        styleInput(dcaWeightsField);

        JPanel formCard = new JPanel(new GridBagLayout());
        formCard.setBackground(PANEL_DARK);
        formCard.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_SUBTLE, 1, true),
                new EmptyBorder(14, 14, 14, 14)
        ));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 8, 8, 8);
        gbc.anchor = GridBagConstraints.WEST;

        gbc.gridx = 0; gbc.gridy = 0;
        formCard.add(createMutedLabel("Investment Budget:"), gbc);
        gbc.gridx = 1;
        formCard.add(dcaBudgetField, gbc);

        gbc.gridx = 0; gbc.gridy = 1;
        formCard.add(createMutedLabel("Target Weights (sum = 1.00):"), gbc);
        gbc.gridx = 1;
        formCard.add(dcaWeightsField, gbc);

        JButton generateBtn = createStyledButton("Generate DCA Orders", ACCENT_BLUE, BG_DARK);
        JButton executeBtn = createStyledButton("Execute Generated Orders", SIGNAL_BULL, BG_DARK);
        generateBtn.addActionListener(e -> handleGenerateDca());
        executeBtn.addActionListener(e -> handleExecuteDcaOrders());

        JPanel buttonsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 6));
        buttonsPanel.setOpaque(false);
        buttonsPanel.add(generateBtn);
        buttonsPanel.add(executeBtn);

        gbc.gridx = 0; gbc.gridy = 2; gbc.gridwidth = 2;
        formCard.add(buttonsPanel, gbc);

        tab.add(formCard, BorderLayout.NORTH);
        return tab;
    }

    private JPanel buildTransactionsTab() {
        JPanel tab = new JPanel(new BorderLayout(8, 8));
        tab.setBackground(BG_DARK);
        tab.setBorder(new EmptyBorder(10, 10, 10, 10));
        JTable txTable = createStyledTable(txModel);
        tab.add(createDarkScrollPane(txTable), BorderLayout.CENTER);
        return tab;
    }

    private JPanel buildBottomLogPanel() {
        JPanel panel = new JPanel(new BorderLayout(4, 4));
        panel.setBackground(PANEL_DARK);
        panel.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_SUBTLE, 1, true),
                new EmptyBorder(6, 8, 6, 8)
        ));

        JLabel title = new JLabel("Activity & Strategy Output");
        title.setForeground(ACCENT_BLUE);
        title.setFont(new Font("SansSerif", Font.BOLD, 12));

        logArea.setEditable(false);
        logArea.setBackground(INPUT_DARK);
        logArea.setForeground(TEXT_PRIMARY);
        logArea.setFont(new Font("Monospaced", Font.PLAIN, 12));

        panel.add(title, BorderLayout.NORTH);
        panel.add(createDarkScrollPane(logArea), BorderLayout.CENTER);
        return panel;
    }

    private JTable createStyledTable(DefaultTableModel model) {
        JTable table = new JTable(model);
        table.setBackground(PANEL_DARK);
        table.setForeground(TEXT_PRIMARY);
        table.setGridColor(BORDER_SUBTLE);
        table.setRowHeight(26);
        table.setFont(new Font("SansSerif", Font.PLAIN, 12));
        table.setSelectionBackground(new Color(30, 58, 138));
        table.setSelectionForeground(TEXT_PRIMARY);

        JTableHeader header = table.getTableHeader();
        header.setBackground(new Color(15, 23, 42));
        header.setForeground(ACCENT_BLUE);
        header.setFont(new Font("SansSerif", Font.BOLD, 12));
        return table;
    }

    private JScrollPane createDarkScrollPane(Component view) {
        JScrollPane sp = new JScrollPane(view);
        sp.getViewport().setBackground(PANEL_DARK);
        sp.setBorder(new LineBorder(BORDER_SUBTLE, 1));
        return sp;
    }

    private JLabel createMutedLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setForeground(TEXT_MUTED);
        lbl.setFont(new Font("SansSerif", Font.BOLD, 12));
        return lbl;
    }

    private void styleInput(JComponent comp) {
        comp.setBackground(INPUT_DARK);
        comp.setForeground(TEXT_PRIMARY);
        comp.setFont(new Font("SansSerif", Font.PLAIN, 12));
        if (comp instanceof JTextField) {
            ((JTextField) comp).setCaretColor(ACCENT_BLUE);
            comp.setBorder(BorderFactory.createCompoundBorder(
                    new LineBorder(BORDER_SUBTLE, 1),
                    new EmptyBorder(4, 6, 4, 6)
            ));
        }
    }

    private JButton createStyledButton(String text, Color bg, Color fg) {
        JButton btn = new JButton(text);
        btn.setBackground(bg);
        btn.setForeground(fg);
        btn.setFocusPainted(false);
        btn.setFont(new Font("SansSerif", Font.BOLD, 12));
        btn.setBorder(new EmptyBorder(6, 12, 6, 12));
        return btn;
    }

    private void handleBuy() {
        try {
            BigDecimal qty = new BigDecimal(qtyField.getText().trim());
            if (qty.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Quantity must be greater than zero.");
            }
            BigDecimal price = new BigDecimal(priceField.getText().trim());
            if (price.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Price not loaded yet. Click 'Sync Symbol' first.");
            }

            String sym = getActiveSymbol();
            Asset asset = createAssetInstance(sym, price);
            portfolio.buyAsset(asset, qty, price);
            latestPrices.put(sym, price);
            appendLog("[BUY OK] Bought " + qty + " " + sym + " @ " + price);
            refreshAll();
        } catch (ScreeningFailedException | InsufficientFundsException | IllegalArgumentException | IllegalStateException ex) {
            appendLog("[BUY REJECTED] " + ex.getMessage());
        }
    }

    private void handleSell() {
        try {
            BigDecimal qty = new BigDecimal(qtyField.getText().trim());
            if (qty.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Quantity must be greater than zero.");
            }
            BigDecimal price = new BigDecimal(priceField.getText().trim());
            if (price.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Price not loaded yet. Click 'Sync Symbol' first.");
            }

            String sym = getActiveSymbol();
            Asset held = findHeldAsset(sym);
            if (held == null || held.getQuantity().compareTo(qty) < 0) {
                throw new InsufficientFundsException("Insufficient holding quantity for " + sym + " to sell " + qty + ".");
            }

            portfolio.sellAsset(sym, qty, price);
            appendLog("[SELL OK] Sold " + qty + " " + sym + " @ " + price);
            refreshAll();
        } catch (InsufficientFundsException | IllegalArgumentException ex) {
            appendLog("[SELL REJECTED] " + ex.getMessage());
        }
    }

    private Asset findHeldAsset(String symbol) {
        for (Asset a : portfolio.getAssets()) {
            if (a.getSymbol().equalsIgnoreCase(symbol)) {
                return a;
            }
        }
        return null;
    }

    private void handleAddCash() {
        try {
            BigDecimal amount = new BigDecimal(addCashField.getText().trim());
            if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Deposit amount must be greater than zero.");
            }
            portfolio.depositCash(amount);
            appendLog("[CASH ADDED] +" + amount);
            refreshAll();
        } catch (IllegalArgumentException ex) {
            appendLog("[CASH ERROR] " + ex.getMessage());
        }
    }

    private Map<String, BigDecimal> parseWeights(String raw) {
        Map<String, BigDecimal> weights = new LinkedHashMap<>();
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Weights field must not be empty.");
        }
        for (String part : raw.split(",")) {
            String[] pair = part.split("=");
            if (pair.length != 2) {
                throw new IllegalArgumentException("Invalid weight entry: '" + part.trim() + "'. Use SYMBOL=WEIGHT.");
            }
            weights.put(pair[0].trim().toUpperCase(), new BigDecimal(pair[1].trim()));
        }
        return weights;
    }

    private void handleGenerateDca() {
        try {
            BigDecimal budget = new BigDecimal(dcaBudgetField.getText().trim());
            Map<String, BigDecimal> weights = parseWeights(dcaWeightsField.getText());
            InvestmentStrategy strategy = new DollarCostAveragingStrategy(weights);

            lastGeneratedOrders = strategy.generateOrders(portfolio, budget);
            appendLog("\n--- " + strategy.getStrategyName() + " (Budget: " + budget + ") ---");
            for (TradeOrder order : lastGeneratedOrders) {
                BigDecimal approxQty = order.getAllocatedBudget()
                        .divide(order.getEstimatedPrice(), 4, RoundingMode.HALF_UP);
                appendLog(order + " | Approx Qty: " + approxQty);
            }
        } catch (IllegalArgumentException ex) {
            appendLog("[DCA ERROR] " + ex.getMessage());
        }
    }

    private void handleExecuteDcaOrders() {
        if (lastGeneratedOrders.isEmpty()) {
            appendLog("[DCA INFO] Generate orders first before executing.");
            return;
        }
        appendLog("\n--- Executing DCA Orders ---");
        for (TradeOrder order : lastGeneratedOrders) {
            String sym = order.getSymbol().toUpperCase();
            try {
                BigDecimal livePrice;
                if ("GOLD_FUND".equalsIgnoreCase(sym)) {
                    livePrice = fetchGoldFundPriceAutomatic();
                } else if (isFundSymbol(sym)) {
                    livePrice = latestPrices.getOrDefault(sym, BigDecimal.ZERO);
                } else {
                    livePrice = marketDataClient.fetchLivePrice(sym);
                }
                if (livePrice == null || livePrice.compareTo(BigDecimal.ZERO) <= 0) {
                    throw new IllegalStateException("No valid price available for " + sym);
                }
                BigDecimal qty = order.getAllocatedBudget().divide(livePrice, 4, RoundingMode.HALF_UP);
                Asset asset = createAssetInstance(sym, livePrice);
                portfolio.buyAsset(asset, qty, livePrice);
                latestPrices.put(sym, livePrice);
                appendLog("[EXECUTED] Bought ~" + qty + " " + sym + " @ " + livePrice);
            } catch (Exception ex) {
                appendLog("[SKIPPED " + sym + "] " + ex.getMessage());
            }
        }
        refreshAll();
    }

    private void refreshAll() {
        BigDecimal cash = portfolio.getCashBalance().setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = portfolio.getTotalPortfolioValue().setScale(2, RoundingMode.HALF_UP);
        BigDecimal invested = total.subtract(cash).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);

        cashLabel.setText(cash.toPlainString());
        investedLabel.setText(invested.toPlainString());
        totalValueLabel.setText(total.toPlainString());

        holdingsModel.setRowCount(0);
        for (Asset a : portfolio.getAssets()) {
            String rowSignal = signalChartPanel.getCurrentSignalForSymbol(a.getSymbol());
            holdingsModel.addRow(new Object[]{
                    a.getSymbol(),
                    a.getAssetType(),
                    a.getQuantity(),
                    a.getAverageBuyPrice(),
                    a.getCurrentPrice(),
                    a.getCurrentMarketValue(),
                    a.calculateUnrealizedPnL(),
                    rowSignal
            });
        }

        txModel.setRowCount(0);
        for (Transaction tx : portfolio.getTransactions()) {
            String raw = tx.toString();
            txModel.addRow(new Object[]{
                    extractField(raw, "type"),
                    extractField(raw, "symbol"),
                    extractField(raw, "quantity"),
                    extractField(raw, "price"),
                    extractField(raw, "total"),
                    raw
            });
        }
    }

    private String extractField(String raw, String key) {
        String search = key + "=";
        int idx = raw.toLowerCase().indexOf(search.toLowerCase());
        if (idx == -1) return "-";
        int start = idx + search.length();
        int end = start;
        while (end < raw.length() && raw.charAt(end) != ',' && raw.charAt(end) != ']') {
            end++;
        }
        return raw.substring(start, end).trim();
    }

    private void appendLog(String message) {
        logArea.append(message + "\n");
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }

    private static class MonthlySignalChartPanel extends JPanel {
        private String currentSymbol = "COMI.CA";
        private List<PricePoint> points = new ArrayList<>();
        private String currentSignal = "HOLD";
        private final Map<String, String> symbolSignals = new LinkedHashMap<>();

        MonthlySignalChartPanel() {
            setBackground(INPUT_DARK);
        }

        String setSeries(String symbol, List<PricePoint> newPoints) {
            this.currentSymbol = symbol;
            this.points = (newPoints != null) ? newPoints : new ArrayList<>();
            this.currentSignal = evaluateSignal(this.points);
            symbolSignals.put(symbol.toUpperCase(), this.currentSignal);
            repaint();
            return this.currentSignal;
        }

        String getCurrentSignalForSymbol(String symbol) {
            return symbolSignals.getOrDefault(symbol.toUpperCase(), currentSignal);
        }

        private String evaluateSignal(List<PricePoint> data) {
            if (data.size() < 3) return "HOLD";
            BigDecimal first = data.get(0).getPrice();
            BigDecimal last = data.get(data.size() - 1).getPrice();

            BigDecimal sum = BigDecimal.ZERO;
            for (PricePoint p : data) {
                sum = sum.add(p.getPrice());
            }
            BigDecimal avg1M = sum.divide(BigDecimal.valueOf(data.size()), 4, RoundingMode.HALF_UP);

            if (last.compareTo(avg1M.multiply(new BigDecimal("0.98"))) <= 0 && last.compareTo(first) < 0) {
                return "BUY (1M Pullback)";
            }
            if (last.compareTo(avg1M.multiply(new BigDecimal("1.05"))) >= 0 && last.compareTo(first) > 0) {
                return "SELL / TAKE PROFIT";
            }
            return "HOLD (1M Trend)";
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            int leftPad = 65;
            int rightPad = 24;
            int topPad = 24;
            int bottomPad = 34;

            int plotW = Math.max(10, w - leftPad - rightPad);
            int plotH = Math.max(10, h - topPad - bottomPad);

            g2.setColor(BORDER_SUBTLE);
            g2.drawLine(leftPad, topPad, leftPad, topPad + plotH);
            g2.drawLine(leftPad, topPad + plotH, leftPad + plotW, topPad + plotH);

            if (points.size() < 2) {
                g2.setColor(TEXT_MUTED);
                g2.drawString("No 1-month chart data loaded for " + currentSymbol, leftPad + 16, topPad + plotH / 2);
                return;
            }

            BigDecimal minP = points.get(0).getPrice();
            BigDecimal maxP = points.get(0).getPrice();
            for (PricePoint p : points) {
                if (p.getPrice().compareTo(minP) < 0) minP = p.getPrice();
                if (p.getPrice().compareTo(maxP) > 0) maxP = p.getPrice();
            }
            if (maxP.compareTo(minP) == 0) {
                maxP = minP.add(BigDecimal.ONE);
            }

            double minVal = minP.doubleValue();
            double maxVal = maxP.doubleValue();

            g2.setColor(TEXT_MUTED);
            g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
            g2.drawString(String.format("%.2f", maxVal), 8, topPad + 10);
            g2.drawString(String.format("%.2f", minVal), 8, topPad + plotH);

            int midIdx = points.size() / 2;
            int lastIdx = points.size() - 1;
            g2.drawString(points.get(0).getDate().toString(), leftPad, topPad + plotH + 18);
            g2.drawString(points.get(midIdx).getDate().toString(), leftPad + plotW / 2 - 30, topPad + plotH + 18);
            g2.drawString(points.get(lastIdx).getDate().toString(), leftPad + plotW - 68, topPad + plotH + 18);

            g2.setColor(ACCENT_BLUE);
            g2.setStroke(new BasicStroke(2.2f));

            int prevX = -1;
            int prevY = -1;
            for (int i = 0; i < points.size(); i++) {
                double ratioX = (double) i / (points.size() - 1);
                double ratioY = (points.get(i).getPrice().doubleValue() - minVal) / (maxVal - minVal);

                int x = leftPad + (int) Math.round(ratioX * plotW);
                int y = topPad + plotH - (int) Math.round(ratioY * plotH);

                if (prevX != -1) {
                    g2.drawLine(prevX, prevY, x, y);
                }
                prevX = x;
                prevY = y;
            }

            Color badgeColor = currentSignal.startsWith("BUY") ? SIGNAL_BULL
                    : (currentSignal.startsWith("SELL") ? SIGNAL_BEAR : SIGNAL_WARN);
            g2.setColor(badgeColor);
            g2.setFont(new Font("SansSerif", Font.BOLD, 12));
            g2.drawString("Signal: " + currentSignal, leftPad + plotW - 180, topPad + 14);
        }
    }
}