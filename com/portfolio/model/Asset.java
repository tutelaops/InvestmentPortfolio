package com.portfolio.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public abstract class Asset {
    private final String symbol;
    private final String name;
    private BigDecimal quantity;
    private BigDecimal averageBuyPrice;
    private BigDecimal currentPrice;
    private MarketType market = MarketType.EGX;

    protected Asset(String symbol, String name, BigDecimal quantity, BigDecimal averageBuyPrice, BigDecimal currentPrice){
        this.symbol = validateText(symbol,"Asset symbol");
        this.name = validateText(name,"Asset name");
        this.quantity = validateNonNegative(quantity,"Quantity");
        this.averageBuyPrice = validateNonNegative(averageBuyPrice,"Average Buy Price");
        this.currentPrice = validateNonNegative(currentPrice,"Current Price");
    }

    //________________<validation methods>_________________________________________________________________________________

    protected String validateText(String value, String fieldName){
        if(value == null || value.isBlank()){
            throw new IllegalArgumentException(fieldName +" must not be empty.");
        }
        return value.trim();
    }

    protected BigDecimal validateNonNegative(BigDecimal value, String fieldName){
        if(value == null || value.compareTo(BigDecimal.ZERO) < 0){
            throw new IllegalArgumentException(fieldName +" must be >= 0.");
        }
        return value;
    }

    //________________ <abstraction methods>_______________________________________________________________________________

    public abstract BigDecimal getCurrentMarketValue();
    public abstract AssetType getAssetType();
    
    public BigDecimal getTotalCostBasis(){
        return quantity.multiply(averageBuyPrice);
    }

    public BigDecimal calculateUnrealizedPnL(){
        return getCurrentMarketValue().subtract(getTotalCostBasis());
    }

    //________________<operations>_________________________________________________________________________________________

    public void addQuantity(BigDecimal addQty, BigDecimal buyPrice){
        BigDecimal validQty = validateNonNegative(addQty,"Added quantity");
        BigDecimal validPrice = validateNonNegative(buyPrice,"Buy price");

        if(validQty.compareTo(BigDecimal.ZERO) == 0){
            return;
        }

        BigDecimal oldCost = this.quantity.multiply(this.averageBuyPrice);
        BigDecimal newCost = validQty.multiply(validPrice);
        BigDecimal newTotalQty = this.quantity.add(validQty);

        this.averageBuyPrice = oldCost.add(newCost).divide(newTotalQty,4,RoundingMode.HALF_UP);
        this.quantity = newTotalQty;
        this.currentPrice = validPrice;
    }

    public void reduceQuantity(BigDecimal soldQty){
        BigDecimal validQty = validateNonNegative(soldQty,"Sold quantity");
    
        if(validQty.compareTo(this.quantity) > 0){
            throw new IllegalArgumentException("Can't sell more quantity than owned!");
        }

        this.quantity = this.quantity.subtract(validQty);
    }

    public void updateCurrentPrice(BigDecimal newPrice){
        this.currentPrice = validateNonNegative(newPrice, "Current price");
    }

    //___________<getters>_________________________________________________________________________________________________
    
    public String getSymbol(){
        return symbol;
    }

    public String getName(){
        return name;
    }

    public BigDecimal getQuantity(){
        return quantity;
    }

    public BigDecimal getAverageBuyPrice(){
        return averageBuyPrice;
    }

    public BigDecimal getCurrentPrice(){
        return currentPrice;
    }

    public MarketType getMarket() {
        return market != null ? market : MarketType.EGX;
   }

    public void setMarket(MarketType market) {
        this.market = market;
    }

    //_______________<ignore case>________________________________________________________________________________________
    @Override
    public boolean equals(Object o){
        if(this == o) return true;
        if(!(o instanceof Asset other)) return false;

        return symbol.equalsIgnoreCase(other.symbol);
    }

    @Override 
    public int hashCode(){
        return Objects.hash(symbol.toUpperCase());
    }

}
