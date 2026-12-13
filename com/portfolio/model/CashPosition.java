package com.portfolio.model;

import java.math.BigDecimal;

public class CashPosition extends Asset{
    private final String currency;

    public CashPosition(String currency, BigDecimal amount){
        super("CASH_"+normalizeCurrency(currency),
        normalizeCurrency(currency)+"cash", amount, BigDecimal.ONE, BigDecimal.ONE);

        this.currency = normalizeCurrency(currency);
    }

    private static String normalizeCurrency(String currency){
        return (currency == null || currency.isBlank()) ? "EGP" : currency.trim().toUpperCase();
    }

    //________________<using abstraction methods>__________________________________________________________________________

    @Override 
    public BigDecimal getCurrentMarketValue(){
        return getQuantity().multiply(BigDecimal.ONE);
    }

    @Override 
    public AssetType getAssetType(){
        return AssetType.Cash;
    }

    //___________<getters>_________________________________________________________________________________________________

    public String getCurrency(){
        return currency;
    }
}