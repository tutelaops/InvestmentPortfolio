package com.portfolio.core;

import com.portfolio.model.MarketType;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

public class MarketSessionGuard {
    public static final ZoneId CAIRO_ZONE = ZoneId.of("Africa/Cairo");

    private final Set<DayOfWeek> egxTradingDays;
    private final LocalTime egxOpenTime;
    private final LocalTime egxCloseTime;
    private final Set<LocalDate> customClosedDates;
    private final Set<LocalDate> customOpenDates;
    private final boolean enforceEgxSession;

    public MarketSessionGuard(LocalTime egxOpenTime, LocalTime egxCloseTime, boolean enforceEgxSession) {
        this.egxTradingDays = EnumSet.of(
                DayOfWeek.SUNDAY,
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY
        );
        this.egxOpenTime = egxOpenTime != null ? egxOpenTime : LocalTime.of(10, 0);
        this.egxCloseTime = egxCloseTime != null ? egxCloseTime : LocalTime.of(14, 30);
        this.customClosedDates = new HashSet<>();
        this.customOpenDates = new HashSet<>();
        this.enforceEgxSession = enforceEgxSession;
    }

    public boolean isMarketOpenNow(MarketType market) {
        if (market != MarketType.EGX || !enforceEgxSession) {
            return true;
        }
        ZonedDateTime nowCairo = ZonedDateTime.now(CAIRO_ZONE);
        LocalDate today = nowCairo.toLocalDate();

        if (customClosedDates.contains(today)) {
            return false;
        }
        boolean isTradingDay = egxTradingDays.contains(nowCairo.getDayOfWeek()) || customOpenDates.contains(today);
        if (!isTradingDay) {
            return false;
        }
        LocalTime nowTime = nowCairo.toLocalTime();
        return !nowTime.isBefore(egxOpenTime) && !nowTime.isAfter(egxCloseTime);
    }

    public String getStatusText(MarketType market) {
        ZonedDateTime nowCairo = ZonedDateTime.now(CAIRO_ZONE);
        if (market == MarketType.EGX) {
            if (!enforceEgxSession) {
                return "EGX: Session check disabled (" + nowCairo.toLocalTime().withNano(0) + " Cairo)";
            }
            return isMarketOpenNow(MarketType.EGX)
                    ? "EGX: OPEN (" + egxOpenTime + " - " + egxCloseTime + " Cairo)"
                    : "EGX: CLOSED (" + egxOpenTime + " - " + egxCloseTime + " Sun-Thu Cairo)";
        }
        return market + ": Ready";
    }
}