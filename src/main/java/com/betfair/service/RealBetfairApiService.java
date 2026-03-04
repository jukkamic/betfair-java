package com.betfair.service;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.betfair.dto.BetfairEvent;
import com.betfair.dto.EventType;
import com.betfair.dto.MarketData;
import com.betfair.dto.Runner;
import com.betfair.service.helpers.BetfairApiHelper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
@ConditionalOnProperty(name = "betfair.mock.enabled", havingValue = "false")
public class RealBetfairApiService implements BetfairApiService {

    private static final Logger logger = LoggerFactory.getLogger(RealBetfairApiService.class);

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private BetfairApiHelper helper;

    public RealBetfairApiService() {
        logger.info("========================================");
        logger.info("RealBetfairApiService initialized - Using REAL Betfair API");
        logger.info("========================================");
    }

    @Override
    public List<EventType> getEventTypes() {
        try {
            logger.info("Getting event types...");

            String sessionToken = helper.getSessionToken();
            logger.info("Session token obtained: {}", sessionToken);

            com.fasterxml.jackson.databind.node.ObjectNode params = objectMapper.createObjectNode();
            params.set("filter", objectMapper.createObjectNode());

            String request = helper.buildRequest("listEventTypes", params);
            logger.info("API request: {}", request);

            String response = helper.callApi(request);
            logger.info("Raw event types response: {}", response);

            return parseEventTypes(response);
        } catch (Exception e) {
            logger.error("Failed to get event types", e);
            return new ArrayList<>();
        }
    }

    @Override
    public List<BetfairEvent> findEvents(String sessionToken, String apiKey, String searchTerm, String eventTypeId) {
        try {
            com.fasterxml.jackson.databind.node.ObjectNode params = objectMapper.createObjectNode();
            params.set("filter", buildEventFilter(searchTerm, eventTypeId));
            String requestBody = helper.buildRequest("listEvents", params);
            String response = helper.callApi(requestBody);
            return parseEvents(response);
        } catch (Exception e) {
            logger.error("Failed to find events", e);
            return new ArrayList<>();
        }
    }

    @Override
    public MarketData getMarketData(String sessionToken, String apiKey, String eventId) {
        try {
            // Get market catalogue with required parameters
            com.fasterxml.jackson.databind.node.ObjectNode catalogueParams = objectMapper.createObjectNode();
            catalogueParams.set("filter", buildMarketFilter(eventId));

            // Add required parameters for listMarketCatalogue
            com.fasterxml.jackson.databind.node.ArrayNode marketProjection = catalogueParams
                    .putArray("marketProjection");
            marketProjection.add("RUNNER_DESCRIPTION");

            catalogueParams.put("sort", "FIRST_TO_START");
            catalogueParams.put("maxResults", "1");

            String catalogueRequest = helper.buildRequest("listMarketCatalogue", catalogueParams);
            String catalogueResponse = helper.callApi(catalogueRequest);
            String marketId = parseMarketId(catalogueResponse);
            List<Runner> runners = parseRunners(catalogueResponse);

            // Get market odds
            JsonNode marketBookParams = buildMarketBookRequest(marketId);
            String oddsRequest = helper.buildRequest("listMarketBook", marketBookParams);
            String oddsResponse = helper.callApi(oddsRequest);
            updateRunnerOdds(runners, oddsResponse);

            double totalImplied = runners.stream()
                    .mapToDouble(runner -> runner.getImpliedProbability() != null ? runner.getImpliedProbability() : 0)
                    .sum();

            return new MarketData("Match Odds", runners, Math.round(totalImplied * 100.0) / 100.0);
        } catch (Exception e) {
            logger.error("Failed to get market data", e);
            return null;
        }
    }

    @Override
    public String getSessionToken(String username, String password, String apiKey) {
        return helper.getSessionToken(username, password, apiKey);
    }

    private JsonNode buildEventFilter(String searchTerm, String eventTypeId) {
        com.fasterxml.jackson.databind.node.ObjectNode filter = objectMapper.createObjectNode();

        // textQuery should be a string, not an array
        filter.put("textQuery", searchTerm);

        // Use eventTypeIds (plural) as required by Betfair API
        if (eventTypeId != null && !eventTypeId.isEmpty()) {
            com.fasterxml.jackson.databind.node.ArrayNode eventTypeIds = filter.putArray("eventTypeIds");
            eventTypeIds.add(eventTypeId);
        }

        return filter;
    }

    private JsonNode buildMarketFilter(String eventId) {
        com.fasterxml.jackson.databind.node.ObjectNode filter = objectMapper.createObjectNode();
        com.fasterxml.jackson.databind.node.ArrayNode eventIds = filter.putArray("eventIds");
        eventIds.add(eventId);

        // Add marketTypeCodes to filter for Match Odds markets (matching Python legacy
        // implementation)
        com.fasterxml.jackson.databind.node.ArrayNode marketTypeCodes = filter.putArray("marketTypeCodes");
        marketTypeCodes.add("RT_MATCH_ODDS");
        marketTypeCodes.add("MATCH_ODDS");

        return filter;
    }

    private JsonNode buildMarketBookRequest(String marketId) {
        com.fasterxml.jackson.databind.node.ObjectNode params = objectMapper.createObjectNode();

        com.fasterxml.jackson.databind.node.ArrayNode marketIds = params.putArray("marketIds");
        marketIds.add(marketId);

        com.fasterxml.jackson.databind.node.ObjectNode priceProjection = params.putObject("priceProjection");
        com.fasterxml.jackson.databind.node.ArrayNode priceData = priceProjection.putArray("priceData");
        priceData.add("EX_BEST_OFFERS");

        return params;
    }

    private List<EventType> parseEventTypes(String response) {
        List<EventType> eventTypes = new ArrayList<>();
        try {
            JsonNode rootNode = objectMapper.readTree(response);

            // Check if there's content to process - use guard clauses to avoid nesting
            if (!rootNode.isArray() || rootNode.size() == 0) {
                logger.info("No content in response - eventTypes is empty");
                return eventTypes;
            }

            JsonNode firstElement = rootNode.get(0);
            if (!firstElement.has("result") || !firstElement.get("result").isArray()) {
                logger.info("No result array in response - eventTypes is empty");
                return eventTypes;
            }

            JsonNode resultArray = firstElement.get("result");
            if (resultArray.size() == 0) {
                logger.info("Result array is empty - eventTypes is empty");
                return eventTypes;
            }

            // Parse JSON-RPC response structure
            for (JsonNode resultItem : resultArray) {
                if (resultItem.has("eventType")) {
                    JsonNode eventTypeNode = resultItem.get("eventType");
                    String id = eventTypeNode.get("id").asText();
                    String name = eventTypeNode.get("name").asText();
                    eventTypes.add(new EventType(id, name));
                }
            }
            logger.info("Event types loaded: {} types", eventTypes.size());
        } catch (Exception e) {
            logger.error("Failed to parse event types from response: {}", response, e);
        }
        return eventTypes;
    }

    private List<BetfairEvent> parseEvents(String response) {
        List<BetfairEvent> events = new ArrayList<>();
        try {
            JsonNode rootNode = objectMapper.readTree(response);

            // Check if there's content to process - use guard clauses to avoid nesting
            if (!rootNode.isArray() || rootNode.size() == 0) {
                logger.info("No content in response - events is empty");
                return events;
            }

            JsonNode firstElement = rootNode.get(0);
            if (!firstElement.has("result") || !firstElement.get("result").isArray()) {
                logger.info("No result array in response - events is empty");
                return events;
            }

            JsonNode resultArray = firstElement.get("result");
            if (resultArray.size() == 0) {
                logger.info("Result array is empty - events is empty");
                return events;
            }

            // Parse JSON-RPC response structure
            for (JsonNode resultItem : resultArray) {
                if (resultItem.has("event")) {
                    JsonNode eventNode = resultItem.get("event");
                    String id = eventNode.get("id").asText();
                    String name = eventNode.get("name").asText();
                    // Create BetfairEvent with openDate as null for now
                    BetfairEvent event = new BetfairEvent();
                    event.setId(id);
                    event.setName(name);
                    events.add(event);
                }
            }
            logger.info("Events loaded: {} events", events.size());
        } catch (Exception e) {
            logger.error("Failed to parse events from response: {}", response, e);
        }
        return events;
    }

    private String parseMarketId(String response) {
        try {
            JsonNode rootNode = objectMapper.readTree(response);

            // Check if there's content to process - use guard clauses to avoid nesting
            if (!rootNode.isArray() || rootNode.size() == 0) {
                logger.info("No content in response - marketId is null");
                return null;
            }

            JsonNode firstElement = rootNode.get(0);
            if (!firstElement.has("result") || !firstElement.get("result").isArray()) {
                logger.info("No result array in response - marketId is null");
                return null;
            }

            JsonNode resultArray = firstElement.get("result");
            if (resultArray.size() == 0) {
                logger.info("Result array is empty - marketId is null");
                return null;
            }

            JsonNode firstResult = resultArray.get(0);
            if (!firstResult.has("marketId")) {
                logger.info("No marketId in result - marketId is null");
                return null;
            }

            return firstResult.get("marketId").asText();
        } catch (Exception e) {
            logger.error("Failed to parse market ID from response: {}", response, e);
        }
        return null;
    }

    private List<Runner> parseRunners(String response) {
        List<Runner> runners = new ArrayList<>();
        try {
            JsonNode rootNode = objectMapper.readTree(response);

            // Check if there's content to process - use guard clauses to avoid nesting
            if (!rootNode.isArray() || rootNode.size() == 0) {
                logger.info("No content in response - runners is empty");
                return runners;
            }

            JsonNode firstElement = rootNode.get(0);
            if (!firstElement.has("result") || !firstElement.get("result").isArray()) {
                logger.info("No result array in response - runners is empty");
                return runners;
            }

            JsonNode resultArray = firstElement.get("result");
            if (resultArray.size() == 0) {
                logger.info("Result array is empty - runners is empty");
                return runners;
            }

            JsonNode firstResult = resultArray.get(0);
            if (!firstResult.has("runners") || !firstResult.get("runners").isArray()) {
                logger.info("No runners array in result - runners is empty");
                return runners;
            }

            JsonNode runnersArray = firstResult.get("runners");
            for (JsonNode runnerNode : runnersArray) {
                long selectionId = runnerNode.get("selectionId").asLong();
                String name = runnerNode.has("runnerName") ? runnerNode.get("runnerName").asText() : "";
                Runner runner = new Runner();
                runner.setSelectionId(selectionId);
                runner.setRunnerName(name);
                runners.add(runner);
            }
            logger.info("Runners loaded: {} runners", runners.size());
        } catch (Exception e) {
            logger.error("Failed to parse runners from response: {}", response, e);
        }
        return runners;
    }

    private void updateRunnerOdds(List<Runner> runners, String oddsResponse) {
        try {
            JsonNode rootNode = objectMapper.readTree(oddsResponse);

            // Check if there's content to process - use guard clauses to avoid nesting
            if (!rootNode.isArray() || rootNode.size() == 0) {
                logger.info("No content in odds response - runner odds not updated");
                return;
            }

            JsonNode firstElement = rootNode.get(0);
            if (!firstElement.has("result") || !firstElement.get("result").isArray()) {
                logger.info("No result array in odds response - runner odds not updated");
                return;
            }

            JsonNode resultArray = firstElement.get("result");
            if (resultArray.size() == 0) {
                logger.info("Result array is empty in odds response - runner odds not updated");
                return;
            }

            JsonNode firstResult = resultArray.get(0);
            if (!firstResult.has("runners") || !firstResult.get("runners").isArray()) {
                logger.info("No runners array in odds response - runner odds not updated");
                return;
            }

            JsonNode runnersArray = firstResult.get("runners");
            for (JsonNode runnerNode : runnersArray) {
                long selectionId = runnerNode.get("selectionId").asLong();

                // Find matching runner
                for (Runner runner : runners) {
                    if (runner.getSelectionId() == selectionId) {
                        // Extract back odds (best price to bet on)
                        if (runnerNode.has("ex") &&
                                runnerNode.get("ex").has("availableToBack") &&
                                runnerNode.get("ex").get("availableToBack").isArray()) {
                            JsonNode backArray = runnerNode.get("ex").get("availableToBack");
                            if (backArray.size() > 0) {
                                double bestBackPrice = backArray.get(0).get("price").asDouble();
                                double bestBackSize = backArray.get(0).get("size").asDouble();
                                List<Runner.Price> availableToBack = new ArrayList<>();
                                availableToBack.add(new Runner.Price(
                                        java.math.BigDecimal.valueOf(bestBackPrice),
                                        java.math.BigDecimal.valueOf(bestBackSize)));
                                runner.setAvailableToBack(availableToBack);
                            }
                        }

                        // Extract lay odds (best price to bet against)
                        if (runnerNode.has("ex") &&
                                runnerNode.get("ex").has("availableToLay") &&
                                runnerNode.get("ex").get("availableToLay").isArray()) {
                            JsonNode layArray = runnerNode.get("ex").get("availableToLay");
                            if (layArray.size() > 0) {
                                double bestLayPrice = layArray.get(0).get("price").asDouble();
                                double bestLaySize = layArray.get(0).get("size").asDouble();
                                List<Runner.Price> availableToLay = new ArrayList<>();
                                availableToLay.add(new Runner.Price(
                                        java.math.BigDecimal.valueOf(bestLayPrice),
                                        java.math.BigDecimal.valueOf(bestLaySize)));
                                runner.setAvailableToLay(availableToLay);
                            }
                        }

                        // Calculate implied probability from best back price
                        if (runner.getAvailableToBack() != null && !runner.getAvailableToBack().isEmpty()) {
                            double backPrice = runner.getAvailableToBack().get(0).getPrice().doubleValue();
                            double impliedProb = 1.0 / backPrice;
                            runner.setImpliedProbability(Math.round(impliedProb * 1000.0) / 1000.0);
                        }
                    }
                }
            }
            logger.info("Runner odds updated");
        } catch (Exception e) {
            logger.error("Failed to update runner odds from response: {}", oddsResponse, e);
        }
    }
}