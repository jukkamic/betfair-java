package com.betfair.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Represents a MarketFilter for Betfair API requests.
 * 
 * According to Betfair API documentation:
 * https://betfair-developer-docs.atlassian.net/wiki/spaces/1smk3cen4v3lu3yomq5qye0ni/pages/2687465/Betting+Type+Definitions#MarketFilter
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MarketFilter {
    
    private List<String> textQuery;
    private List<String> eventIds;
    private List<String> eventTypes;
    private List<String> competitionIds;
    private List<String> marketIds;
    private List<String> venues;
    private Boolean bspOnly;
    private Boolean turnInPlayEnabled;
    private Boolean inPlayOnly;
    private List<MarketFilterMarketBettingType> marketBettingTypes;
    private List<MarketFilterMarketType> marketTypes;
    private String withOrders;
    private List<MarketFilterPriceData> priceData;
    private String sort;
    
    public MarketFilter() {
    }
    
    public MarketFilter(List<String> textQuery, List<String> eventIds) {
        this.textQuery = textQuery;
        this.eventIds = eventIds;
    }
    
    public List<String> getTextQuery() {
        return textQuery;
    }
    
    public void setTextQuery(List<String> textQuery) {
        this.textQuery = textQuery;
    }
    
    public List<String> getEventIds() {
        return eventIds;
    }
    
    public void setEventIds(List<String> eventIds) {
        this.eventIds = eventIds;
    }
    
    public List<String> getEventTypes() {
        return eventTypes;
    }
    
    public void setEventTypes(List<String> eventTypes) {
        this.eventTypes = eventTypes;
    }
    
    public List<String> getCompetitionIds() {
        return competitionIds;
    }
    
    public void setCompetitionIds(List<String> competitionIds) {
        this.competitionIds = competitionIds;
    }
    
    public List<String> getMarketIds() {
        return marketIds;
    }
    
    public void setMarketIds(List<String> marketIds) {
        this.marketIds = marketIds;
    }
    
    public List<String> getVenues() {
        return venues;
    }
    
    public void setVenues(List<String> venues) {
        this.venues = venues;
    }
    
    public Boolean getBspOnly() {
        return bspOnly;
    }
    
    public void setBspOnly(Boolean bspOnly) {
        this.bspOnly = bspOnly;
    }
    
    public Boolean getTurnInPlayEnabled() {
        return turnInPlayEnabled;
    }
    
    public void setTurnInPlayEnabled(Boolean turnInPlayEnabled) {
        this.turnInPlayEnabled = turnInPlayEnabled;
    }
    
    public Boolean getInPlayOnly() {
        return inPlayOnly;
    }
    
    public void setInPlayOnly(Boolean inPlayOnly) {
        this.inPlayOnly = inPlayOnly;
    }
    
    public List<MarketFilterMarketBettingType> getMarketBettingTypes() {
        return marketBettingTypes;
    }
    
    public void setMarketBettingTypes(List<MarketFilterMarketBettingType> marketBettingTypes) {
        this.marketBettingTypes = marketBettingTypes;
    }
    
    public List<MarketFilterMarketType> getMarketTypes() {
        return marketTypes;
    }
    
    public void setMarketTypes(List<MarketFilterMarketType> marketTypes) {
        this.marketTypes = marketTypes;
    }
    
    public String getWithOrders() {
        return withOrders;
    }
    
    public void setWithOrders(String withOrders) {
        this.withOrders = withOrders;
    }
    
    public List<MarketFilterPriceData> getPriceData() {
        return priceData;
    }
    
    public void setPriceData(List<MarketFilterPriceData> priceData) {
        this.priceData = priceData;
    }
    
    public String getSort() {
        return sort;
    }
    
    public void setSort(String sort) {
        this.sort = sort;
    }
    
    /**
     * Market betting types enum
     */
    public enum MarketFilterMarketBettingType {
        ODDS,
        LINE,
        RANGE,
        ASIAN_HANDICAP_DOUBLE_LINE,
        ASIAN_HANDICAP_SINGLE_LINE,
        FIXED_ODDS
    }
    
    /**
     * Market types enum
     */
    public enum MarketFilterMarketType {
        A,
        MATCH_ODDS,
        OVER_UNDER_05,
        OVER_UNDER_15,
        OVER_UNDER_25,
        OVER_UNDER_35,
        OVER_UNDER_45,
        OVER_UNDER_55,
        OVER_UNDER_65,
        OVER_UNDER_75,
        OVER_UNDER_85,
        WINNER,
        PLACE,
        EACH_WAY,
        FIRST_HALF_GOALS_012,
        FIRST_HALF_GOALS_345,
        FIRST_HALF_GOALS_6MORE,
        SECOND_HALF_GOALS_012,
        SECOND_HALF_GOALS_345,
        SECOND_HALF_GOALS_6MORE,
        HALFTIME_FULLTIME_RESULT,
        HALFTIME_FULLTIME_SCORE,
        CORRECT_SCORE,
        HALFTIME_CORRECT_SCORE,
        HALFTIME_SCORE,
        TOTAL_GOALS,
        NUMBER_OF_GOALS,
        GOAL_SCORER,
        PLAYER_GOAL_SCORE,
        FIRST_TEAM_TO_SCORE,
        LAST_TEAM_TO_SCORE,
        HOME_TEAM_TO_SCORE_BOTH_TEAMS_TO_SCORE,
        AWAY_TEAM_TO_SCORE_BOTH_TEAMS_TO_SCORE,
        MATCH_RESULT_AND_BOTH_TEAMS_TO_SCORE,
        DRAW_NO_BET,
        ASIAN_HANDICAP,
        ASIAN_LINE_CORNER_KICKS,
        ASIAN_LINE_BOOKINGS,
        ASIAN_LINE_GOAL_MINUTE
    }
    
    /**
     * Price data enum
     */
    public enum MarketFilterPriceData {
        SP_AVAILABLE,
        SP_TRADED,
        EX_BEST_OFFERS,
        EX_ALL_OFFERS,
        EX_TRADED
    }
}