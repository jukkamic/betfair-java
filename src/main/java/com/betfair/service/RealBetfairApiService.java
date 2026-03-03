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
            
            String sessionToken = getSessionToken(username, password, apiKey);
            logger.info("Session token obtained: {}", sessionToken);
            
            com.fasterxml.jackson.databind.node.ObjectNode params = objectMapper.createObjectNode();
            params.set("filter", buildFilter());
            
            String request = buildRequest("listEventTypes", params);
            logger.info("API request: {}", request);
            
            String response = callApi("listEventTypes", request);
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
            String requestBody = buildRequest("listMarketCatalogue", params);
            String response = callApi("listMarketCatalogue", requestBody);
            return parseEvents(response);
        } catch (Exception e) {
            logger.error("Failed to find events", e);
            return new ArrayList<>();
        }
    }

    @Override
    public MarketData getMarketData(String sessionToken, String apiKey, String eventId) {
        try {
            // Get market catalogue
            com.fasterxml.jackson.databind.node.ObjectNode catalogueParams = objectMapper.createObjectNode();
            catalogueParams.set("filter", buildMarketFilter(eventId));
            String catalogueRequest = buildRequest("listMarketCatalogue", catalogueParams);
            String catalogueResponse = callApi("listMarketCatalogue", catalogueRequest);
            String marketId = parseMarketId(catalogueResponse);
            List<Runner> runners = parseRunners(catalogueResponse);

            // Get market odds
            JsonNode marketBookParams = buildMarketBookRequest(marketId);
            String oddsRequest = buildRequest("listMarketBook", marketBookParams);
            String oddsResponse = callApi("listMarketBook", oddsRequest);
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
        try {
            logger.info("Attempting to login to Betfair v6...");
            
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
                    
                    logger.info("Login response status: {}", statusCode);
                    logger.debug("Login response body: {}", responseBody);
                    
                    if (statusCode != 200) {
                        throw new RuntimeException("Login failed with status: " + statusCode + 
                            (locationHeader != null ? ", redirect to: " + locationHeader : "") + 
                            ", body: " + responseBody);
                    }
                    
                    // Parse session token from response
                    JsonNode jsonNode = objectMapper.readTree(responseBody);
                    logger.info("Betfair loginStatus response: {}", jsonNode.get("loginStatus").asText());
                    
                    if (!jsonNode.has("sessionToken")) {
                        throw new RuntimeException("No sessionToken in response: " + responseBody);
                    }
                    
                    String sessionToken = jsonNode.get("sessionToken").asText();
                    logger.info("Successfully obtained session token");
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

    private String callApi(String endpoint, String requestBody) throws IOException {
        // For JSON-RPC, endpoint is base URL (method name is in request body)
        // For REST, we append the endpoint name to base URL
        String fullUrl = BETFAIR_API_URL;
        if (!endpoint.startsWith("listEventTypes") && !endpoint.startsWith("listMarketCatalogue") && !endpoint.startsWith("listMarketBook")) {
            fullUrl += endpoint;
        }
        
        logger.info("Calling API endpoint: {}", fullUrl);
        logger.info("Request body: {}", requestBody);
        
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
            httpPost.setHeader("X-Authentication", getSessionToken(username, password, apiKey));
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
        // Build filter for event search
        return objectMapper.createObjectNode();
    }

    private JsonNode buildMarketFilter(String eventId) {
        // Build filter for market data
        return objectMapper.createObjectNode();
    }

    private JsonNode buildMarketBookRequest(String marketId) {
        return objectMapper.createObjectNode();
    }

    private List<EventType> parseEventTypes(String response) {
        List<EventType> eventTypes = new ArrayList<>();
        try {
            JsonNode rootNode = objectMapper.readTree(response);
            
            // Parse JSON-RPC response structure
            if (rootNode.isArray() && rootNode.size() > 0) {
                JsonNode firstElement = rootNode.get(0);
                if (firstElement.has("result") && firstElement.get("result").isArray()) {
                    JsonNode resultArray = firstElement.get("result");
                    for (JsonNode resultItem : resultArray) {
                        if (resultItem.has("eventType")) {
                            JsonNode eventTypeNode = resultItem.get("eventType");
                            String id = eventTypeNode.get("id").asText();
                            String name = eventTypeNode.get("name").asText();
                            eventTypes.add(new EventType(id, name));
                        }
                    }
                }
            }
            logger.info("Event types loaded: {} types", eventTypes.size());
        } catch (Exception e) {
            logger.error("Failed to parse event types from response: {}", response, e);
        }
        return eventTypes;
    }

    private List<BetfairEvent> parseEvents(String response) {
        // Parse JSON response and extract events
        List<BetfairEvent> events = new ArrayList<>();
        // Add parsing logic here
        return events;
    }

    private String parseMarketId(String response) {
        // Parse market ID from response
        return "1";
    }

    private List<Runner> parseRunners(String response) {
        // Parse runners from market catalogue
        List<Runner> runners = new ArrayList<>();
        // Add parsing logic here
        return runners;
    }

    private void updateRunnerOdds(List<Runner> runners, String oddsResponse) {
        // Update odds from market book response
        // Add parsing logic here
    }
}