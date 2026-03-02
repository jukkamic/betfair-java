package com.betfair.dto;

import java.util.List;

public class MarketData {
    private String marketName;
    private List<Runner> runners;
    private Double totalImpliedProbability;

    public MarketData() {}

    public MarketData(String marketName, List<Runner> runners, Double totalImpliedProbability) {
        this.marketName = marketName;
        this.runners = runners;
        this.totalImpliedProbability = totalImpliedProbability;
    }

    public String getMarketName() {
        return marketName;
    }

    public void setMarketName(String marketName) {
        this.marketName = marketName;
    }

    public List<Runner> getRunners() {
        return runners;
    }

    public void setRunners(List<Runner> runners) {
        this.runners = runners;
    }

    public Double getTotalImpliedProbability() {
        return totalImpliedProbability;
    }

    public void setTotalImpliedProbability(Double totalImpliedProbability) {
        this.totalImpliedProbability = totalImpliedProbability;
    }
}