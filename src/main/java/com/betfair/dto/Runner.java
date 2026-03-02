package com.betfair.dto;

import java.math.BigDecimal;
import java.util.List;

public class Runner {
    private Long selectionId;
    private String runnerName;
    private List<Price> availableToBack;
    private List<Price> availableToLay;
    private Double impliedProbability;

    public Runner() {}

    public Long getSelectionId() {
        return selectionId;
    }

    public void setSelectionId(Long selectionId) {
        this.selectionId = selectionId;
    }

    public String getRunnerName() {
        return runnerName;
    }

    public void setRunnerName(String runnerName) {
        this.runnerName = runnerName;
    }

    public List<Price> getAvailableToBack() {
        return availableToBack;
    }

    public void setAvailableToBack(List<Price> availableToBack) {
        this.availableToBack = availableToBack;
    }

    public List<Price> getAvailableToLay() {
        return availableToLay;
    }

    public void setAvailableToLay(List<Price> availableToLay) {
        this.availableToLay = availableToLay;
    }

    public Double getImpliedProbability() {
        return impliedProbability;
    }

    public void setImpliedProbability(Double impliedProbability) {
        this.impliedProbability = impliedProbability;
    }

    public static class Price {
        private BigDecimal price;
        private BigDecimal size;

        public Price() {}

        public Price(BigDecimal price, BigDecimal size) {
            this.price = price;
            this.size = size;
        }

        public BigDecimal getPrice() {
            return price;
        }

        public void setPrice(BigDecimal price) {
            this.price = price;
        }

        public BigDecimal getSize() {
            return size;
        }

        public void setSize(BigDecimal size) {
            this.size = size;
        }
    }
}