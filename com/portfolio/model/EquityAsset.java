package com.portfolio.model;

import java.math.BigDecimal;

public class EquityAsset extends Asset{
    private final String sector;
    private BigDecimal marketCap;
    private BigDecimal totalDebt;
    private BigDecimal nonOprationIncome;
    private BigDecimal totalRevenue;

    public EquityAsset(String symbol, String name, String sector,
        BigDecimal quantity, BigDecimal averageBuyPrice, BigDecimal currentPrice,
        BigDecimal marketCap, BigDecimal totalDebt, BigDecimal nonOprationIncome, BigDecimal totalRevenue){
            super(symbol, name, quantity, averageBuyPrice, currentPrice);
            this.sector = validateText(sector, "Asset sector");
            this.marketCap = validateNonNegative(marketCap, "Market cap");
            this.totalDebt = validateNonNegative(totalDebt, "Total debt");
            this.nonOprationIncome = validateNonNegative(nonOprationIncome, "NonOpration income");
            this.totalRevenue = validateNonNegative(totalRevenue, "Total revenue");
    }

    //________________<using abstraction methods>__________________________________________________________________________
    
    @Override 
    public BigDecimal getCurrentMarketValue(){
        return getQuantity().multiply(getCurrentPrice());
    }

    @Override 
    public AssetType getAssetType(){
        return AssetType.EQUITY;
    }

    //___________<getters>_________________________________________________________________________________________________

    public String getSector(){
        return sector;
    }

    public BigDecimal getMarketCap(){
        return marketCap;
    }

    public BigDecimal getTotalDebt(){
        return totalDebt;
    }

    public BigDecimal getNonOperationIncome(){
        return nonOprationIncome;
    }

    public BigDecimal getTotalRevenue(){
        return totalRevenue;
    }

    //______________________<update financial metrics>_____________________________________________________________________
    
    public void updateFinancialMetrics(BigDecimal marketCap, BigDecimal totalDebt, 
        BigDecimal nonOprationIncome, BigDecimal totalRevenue){
        this.marketCap = validateNonNegative(marketCap, "Market cap");
        this.totalDebt = validateNonNegative(totalDebt, "Total debt");
        this.nonOprationIncome = validateNonNegative(nonOprationIncome, "NonOpration income");
        this.totalRevenue = validateNonNegative(totalRevenue, "Total revenue");
    }
}