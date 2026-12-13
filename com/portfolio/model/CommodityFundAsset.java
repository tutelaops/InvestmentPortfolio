package com.portfolio.model;

import java.math.BigDecimal;

public class CommodityFundAsset extends Asset{
    private final String underlyingCommodity;
    private final boolean physicalBacked;

    public CommodityFundAsset(String symbol, String name, String underlyingCommodity, 
        boolean physicalBacked, BigDecimal quantity, BigDecimal averageBuyPrice, BigDecimal currentPrice){
            super(symbol, name, quantity, averageBuyPrice, currentPrice);
            this.underlyingCommodity = validateText(underlyingCommodity, "Underlying commodity");
            this.physicalBacked = physicalBacked;
    }

    //________________<using abstraction methods>__________________________________________________________________________

    @Override 
    public BigDecimal getCurrentMarketValue(){
        return getQuantity().multiply(getCurrentPrice());
    }

    @Override 
    public AssetType getAssetType(){
        return AssetType.Commodity_Fund;
    }

    //___________<getters>_________________________________________________________________________________________________

    public String getUnderlyingCommodity(){
        return underlyingCommodity;
    }

    public boolean isPhysicalBacked(){
        return physicalBacked;
    }
}
