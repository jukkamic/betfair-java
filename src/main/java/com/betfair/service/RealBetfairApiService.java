package com.betfair.service;

import java.io.FileInputStream;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.List;

import javax.net.ssl.SSLContext;

import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.CloseableHttpResponse;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.client5.http.ssl.SSLConnectionSocketFactory;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.ssl.SSLContexts;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.betfair.dto.BetfairEvent;
import com.betfair.dto.EventType;
import com.betfair.dto.MarketData;
import com.betfair.dto.Runner;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
@ConditionalOnProperty(name = "betfair.mock.enabled", havingValue = "false")
public class RealBetfairApiService implements BetfairApiService {

    private static final Logger logger = LoggerFactory.getLogger(RealBetfairApiService.class);
    private static final String BETFAIR_API_URL = "https://api.betfair.com/exchange/betting/json-rpc/v1";
    private static final String LOGIN_URL = "https://identitysso-cert.betfair.com/api/certlogin";

    @Value("${betfair.username:}")
    private String username;

    @Value("${betfair.password:}")
    private String password;

    @Value("${betfair.api-key:}")
    private String apiKey;

    @Value("${betfair.certificate-path}")
    private String certificatePath;

    @Value("${betfair.certificate-password:}")
    private String certificatePassword;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private String cachedSessionToken;

    public RealBetfairApiService() {
        logger.info("========================================");
        logger.info("RealBetfairApiService initialized - Using REAL Betfair API");
        logger.info("========================================");
    }

    @Override
    public List<EventType> getEventTypes() {
        try {
            logger.info("Getting event types...");
            logger.info("Username: {}, API Key: {}", username, apiKey != null ? apiKey.substring(0, Math.min(10, apiKey.length())) + "..." : "null");
            
            String sessionToken = getSessionToken();
            logger.info("Session token obtained: {}", sessionToken);
            
            com.fasterxml.jackson.databind.node.ObjectNode params = objectMapper.createObjectNode();
            params.set("filter", buildFilter());
            
            String request = buildRequest("listEventTypes", params);
            logger.info("API request: {}", request);
            
            String response = callApi(request);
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
            String requestBody = buildRequest("listEvents", params);
            String response = callApi(requestBody);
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
            com.fasterxml.jackson.databind.node.ArrayNode marketProjection = catalogueParams.putArray("marketProjection");
            marketProjection.add("RUNNER_DESCRIPTION");
            
            catalogueParams.put("sort", "FIRST_TO_START");
            catalogueParams.put("maxResults", "1");
            
            String catalogueRequest = buildRequest("listMarketCatalogue", catalogueParams);
            String catalogueResponse = callApi(catalogueRequest);
            String marketId = parseMarketId(catalogueResponse);
            List<Runner> runners = parseRunners(catalogueResponse);

            // Get market odds
            JsonNode marketBookParams = buildMarketBookRequest(marketId);
            String oddsRequest = buildRequest("listMarketBook", marketBookParams);
            String oddsResponse = callApi(oddsRequest);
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
        // Return cached token if available
        if (cachedSessionToken != null && !cachedSessionToken.isEmpty()) {
            logger.debug("Using cached session token");
            return cachedSessionToken;
        }
        
        // Get new token if not cached
        logger.info("No cached session token, getting new one...");
        return getNewSessionToken();
    }
    
    private String getSessionToken() {
        return getSessionToken(username, password, apiKey);
    }
    
    private String getNewSessionToken() {
        try {
            logger.info("Attempting to login to Betfair v7...");
            
            // Create SSL context with client certificate
            SSLContext sslContext = createSSLContext();
            SSLConnectionSocketFactory sslSocketFactory = new SSLConnectionSocketFactory(sslContext);
            
            PoolingHttpClientConnectionManager cm = PoolingHttpClientConnectionManagerBuilder.create()
                    .setSSLSocketFactory(sslSocketFactory)
                    .build();
            
            // Disable automatic redirects to avoid circular redirect issues
            org.apache.hc.client5.http.config.RequestConfig requestConfig = org.apache.hc.client5.http.config.RequestConfig.custom()
                    .setRedirectsEnabled(false)
                    .build();
            
            try (CloseableHttpClient httpClient = HttpClients.custom()
                    .setConnectionManager(cm)
                    .setDefaultRequestConfig(requestConfig)
                    .build()) {
                
                HttpPost httpPost = new HttpPost(LOGIN_URL);
                httpPost.setHeader("Content-Type", "application/x-www-form-urlencoded");
                httpPost.setHeader("X-Application", apiKey);
                
                // URL-encode username and password as required by Betfair API
                String encodedUsername = URLEncoder.encode(username, StandardCharsets.UTF_8);
                String encodedPassword = URLEncoder.encode(password, StandardCharsets.UTF_8);
                String formData = String.format("username=%s&password=%s", encodedUsername, encodedPassword);
                httpPost.setEntity(new StringEntity(formData, ContentType.APPLICATION_FORM_URLENCODED));
                
                try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
                    int statusCode = response.getCode();
                    
                    // Check for Location header on redirects
                    String locationHeader = null;
                    if (response.containsHeader("Location")) {
                        locationHeader = response.getFirstHeader("Location").getValue();
                        logger.info("Login redirect location: {}", locationHeader);
                    }
                    
                    // Only read body if we have content
                    String responseBody = "";
                    if (response.getEntity() != null) {
                        responseBody = new String(response.getEntity().getContent().readAllBytes());
                    }
                    
                    int substrLen = responseBody.length() > 100 ? 100 : responseBody.length() - 1;
                    logger.info("Login response status: {}", statusCode);

                    logger.debug("Login response body: {}",  responseBody.substring(0,substrLen));
                    
                    if (statusCode != 200) {
                        throw new RuntimeException("Login failed with status: " + statusCode + 
                            (locationHeader != null ? ", redirect to: " + locationHeader : "") + 
                            ", body: " + responseBody.substring(0,substrLen));
                    }
                    
                    // Parse session token from response
                    JsonNode jsonNode = objectMapper.readTree(responseBody);
                    logger.info("Betfair loginStatus response: {}", jsonNode.get("loginStatus").asText());
                    
                    if (!jsonNode.has("sessionToken")) {
                        throw new RuntimeException("No sessionToken in response: " + responseBody.substring(0,substrLen));
                    }
                    
                    String sessionToken = jsonNode.get("sessionToken").asText();
                    logger.info("Successfully obtained session token");
                    cachedSessionToken = sessionToken; // Cache the token
                    return sessionToken;
                }
            }
        } catch (Exception e) {
            logger.error("Failed to get session token", e);
            throw new RuntimeException("Failed to authenticate with Betfair: " + e.getMessage(), e);
        }
    }

    private SSLContext createSSLContext() throws Exception {
        logger.info("Loading SSL certificate from: {}", certificatePath);
        logger.info("Certificate password: {}", certificatePassword.isEmpty() ? "(empty)" : "***");
                
        KeyStore keyStore = KeyStore.getInstance("PKCS12");
        
        // Use empty string for keystore password if none is set
        char[] keystorePassword = (certificatePassword != null && !certificatePassword.isEmpty()) 
                ? certificatePassword.toCharArray() 
                : new char[0];
        
        try (FileInputStream keystoreStream = new FileInputStream(certificatePath)) {
            keyStore.load(keystoreStream, keystorePassword);
        }
        
        logger.info("KeyStore loaded with {} aliases", keyStore.size());
        
        return SSLContexts.custom()
                .loadKeyMaterial(keyStore, keystorePassword)
                .build();
    }

    private String buildRequest(String method, JsonNode params) {
        // Build JSON-RPC request for Betfair API
        return String.format(
            "[{\"jsonrpc\":\"2.0\",\"method\":\"SportsAPING/v1.0/%s\",\"params\":%s,\"id\":1}]",
            method,
            params.toString()
        );
    }

    private String callApi(String requestBody) throws IOException {
        // For Betfair JSON-RPC API, all calls go to the same base URL
        // The method name is in the JSON request body, not the URL
        String fullUrl = BETFAIR_API_URL;
        
        logger.info("Calling API endpoint: {}", fullUrl);
        logger.info("Request body: {}", requestBody);
        
        // Get cached session token
        String sessionToken = getSessionToken();
        
        // Create SSL context with client certificate
        SSLContext sslContext;
        try {
            sslContext = createSSLContext();
        } catch (Exception e) {
            logger.error("Failed to create SSL context", e);
            throw new IOException("Failed to create SSL context: " + e.getMessage(), e);
        }
        
        SSLConnectionSocketFactory sslSocketFactory = new SSLConnectionSocketFactory(sslContext);
        
        PoolingHttpClientConnectionManager cm = PoolingHttpClientConnectionManagerBuilder.create()
                    .setSSLSocketFactory(sslSocketFactory)
                    .build();
            try (CloseableHttpClient httpClient = HttpClients.custom()
                    .setConnectionManager(cm)
                    .build()) {
            
            HttpPost httpPost = new HttpPost(fullUrl);
            httpPost.setHeader("Content-Type", "application/json");
            httpPost.setHeader("X-Authentication", sessionToken);
            httpPost.setHeader("X-Application", apiKey);
            httpPost.setEntity(new StringEntity(requestBody, ContentType.APPLICATION_JSON));

            try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
                int statusCode = response.getCode();
                String responseBody = new String(response.getEntity().getContent().readAllBytes());
                logger.info("API response status: {}", statusCode);
                logger.info("API response body: {}", responseBody);
                return responseBody;
            }
        } catch (IOException e) {
            logger.error("IOException when calling API: {}", e.getMessage(), e);
            throw e;
        }
    }

    private JsonNode buildFilter() {
        return objectMapper.createObjectNode();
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
        
        // Add marketTypeCodes to filter for Match Odds markets (matching Python legacy implementation)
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
                                    java.math.BigDecimal.valueOf(bestBackSize)
                                ));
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
                                    java.math.BigDecimal.valueOf(bestLaySize)
                                ));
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