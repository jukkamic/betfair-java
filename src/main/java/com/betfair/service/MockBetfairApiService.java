package com.betfair.service;

import com.betfair.dto.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@ConditionalOnProperty(name = "betfair.mock.enabled", havingValue = "true", matchIfMissing = true)
public class MockBetfairApiService implements BetfairApiService {

    private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(MockBetfairApiService.class);
    private final EventTypesLoader eventTypesLoader;

    public MockBetfairApiService(EventTypesLoader eventTypesLoader) {
        this.eventTypesLoader = eventTypesLoader;
        logger.info("MockBetfairApiService initialized - Using MOCK API");
    }

    @Override
    public List<EventType> getEventTypes() {
        return eventTypesLoader.getEventTypes();
    }

    @Override
    public List<BetfairEvent> findEvents(String sessionToken, String apiKey, String searchTerm, String eventTypeId) {
        List<BetfairEvent> results = new ArrayList<>();
        String lowerSearchTerm = searchTerm.toLowerCase();

        // Mock responses for specific search terms
        if (lowerSearchTerm.contains("detroit")) {
            results.add(new BetfairEvent(
                "1", 
                "Detroit Lions vs Green Bay Packers", 
                LocalDateTime.now().plusDays(1)
            ));
            results.add(new BetfairEvent(
                "2", 
                "Detroit Tigers vs Chicago White Sox", 
                LocalDateTime.now().plusDays(2)
            ));
        } else if (lowerSearchTerm.contains("freiburg")) {
            results.add(new BetfairEvent(
                "3", 
                "SC Freiburg vs Bayern Munich", 
                LocalDateTime.now().plusDays(1)
            ));
            results.add(new BetfairEvent(
                "4", 
                "Borussia Dortmund vs SC Freiburg", 
                LocalDateTime.now().plusDays(3)
            ));
        }

        return results;
    }

    @Override
    public MarketData getMarketData(String sessionToken, String apiKey, String eventId) {
        List<Runner> runners = new ArrayList<>();

        // Create mock runners with odds
        Runner runner1 = new Runner();
        runner1.setSelectionId(1L);
        runner1.setRunnerName("Home Team");
        runner1.setAvailableToBack(List.of(
            new Runner.Price(new BigDecimal("2.50"), new BigDecimal("100")),
            new Runner.Price(new BigDecimal("2.60"), new BigDecimal("50"))
        ));
        runner1.setAvailableToLay(List.of(
            new Runner.Price(new BigDecimal("2.55"), new BigDecimal("80"))
        ));
        runner1.setImpliedProbability(40.0);
        runners.add(runner1);

        Runner runner2 = new Runner();
        runner2.setSelectionId(2L);
        runner2.setRunnerName("Away Team");
        runner2.setAvailableToBack(List.of(
            new Runner.Price(new BigDecimal("3.00"), new BigDecimal("100"))
        ));
        runner2.setAvailableToLay(List.of(
            new Runner.Price(new BigDecimal("3.05"), new BigDecimal("75"))
        ));
        runner2.setImpliedProbability(33.33);
        runners.add(runner2);

        Runner runner3 = new Runner();
        runner3.setSelectionId(3L);
        runner3.setRunnerName("The Draw");
        runner3.setAvailableToBack(List.of(
            new Runner.Price(new BigDecimal("3.40"), new BigDecimal("100"))
        ));
        runner3.setAvailableToLay(List.of(
            new Runner.Price(new BigDecimal("3.45"), new BigDecimal("60"))
        ));
        runner3.setImpliedProbability(29.41);
        runners.add(runner3);

        double totalImplied = runners.stream()
            .mapToDouble(Runner::getImpliedProbability)
            .sum();

        return new MarketData("Match Odds", runners, Math.round(totalImplied * 100.0) / 100.0);
    }

    @Override
    public String getSessionToken(String username, String password, String apiKey) {
        // Mock session token
        return "mock-session-token-" + System.currentTimeMillis();
    }
}