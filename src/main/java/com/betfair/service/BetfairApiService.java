package com.betfair.service;

import com.betfair.dto.*;

import java.util.List;

public interface BetfairApiService {
    
    List<EventType> getEventTypes();
    
    List<BetfairEvent> findEvents(String sessionToken, String apiKey, String searchTerm, String eventTypeId);
    
    MarketData getMarketData(String sessionToken, String apiKey, String eventId);
    
    String getSessionToken(String username, String password, String apiKey);
}