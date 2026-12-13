package com.portfolio.core;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

public class Transaction {
    private final String transactionId;
    private final TransactionType type;
    private final String symbol;
    private final BigDecimal quantity;
    private final BigDecimal pricePerUnit;
    private final BigDecimal totalAmount;
    private final LocalDateTime timestamp;

    public Transaction(TransactionType type, String symbol, BigDecimal quantity, BigDecimal pricePerUnit) {
        this.transactionId = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        this.type = Objects.requireNonNull(type, "TransactionType must not be null.");
        this.symbol = Objects.requireNonNull(symbol, "Symbol must not be null.");
        this.quantity = validatePositive(quantity, "Quantity");
        this.pricePerUnit = validateNonNegative(pricePerUnit, "Price per unit");
        this.totalAmount = this.quantity.multiply(this.pricePerUnit);
        this.timestamp = LocalDateTime.now();
    }

    //________________<validation methods>_________________________________________________________________________________


    private BigDecimal validatePositive(BigDecimal value, String fieldName) {
        if (value == null || value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(fieldName + " must be greater than zero.");
        }
        return value;
    }

    private BigDecimal validateNonNegative(BigDecimal value, String fieldName) {
        if (value == null || value.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(fieldName + " must be >= 0.");
        }
        return value;
    }

    //___________<getters>_________________________________________________________________________________________________

    public String getTransactionId() {
        return transactionId;
    }

    public TransactionType getType() {
        return type;
    }

    public String getSymbol() {
        return symbol;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public BigDecimal getPricePerUnit() {
        return pricePerUnit;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    @Override
    public String toString() {
        return String.format("[%s] %s | %s | qty=%s | price=%s | total=%s | at=%s",
                transactionId, type, symbol, quantity, pricePerUnit, totalAmount, timestamp);
    }
}
