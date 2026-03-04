package com.betfair.service.helpers;

import java.io.FileInputStream;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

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
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class BetfairApiHelper {

    private static final Logger logger = LoggerFactory.getLogger(BetfairApiHelper.class);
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

    public String callApi(String requestBody) throws IOException {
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

    public String getSessionToken() {
        return getSessionToken(username, password, apiKey);
    }

    public String getNewSessionToken() {
        try {
            logger.info("Attempting to login to Betfair v7...");

            // Create SSL context with client certificate
            SSLContext sslContext = createSSLContext();
            SSLConnectionSocketFactory sslSocketFactory = new SSLConnectionSocketFactory(sslContext);

            PoolingHttpClientConnectionManager cm = PoolingHttpClientConnectionManagerBuilder.create()
                    .setSSLSocketFactory(sslSocketFactory)
                    .build();

            // Disable automatic redirects to avoid circular redirect issues
            org.apache.hc.client5.http.config.RequestConfig requestConfig = org.apache.hc.client5.http.config.RequestConfig
                    .custom()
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

                    logger.debug("Login response body: {}", responseBody.substring(0, substrLen));

                    if (statusCode != 200) {
                        throw new RuntimeException("Login failed with status: " + statusCode +
                                (locationHeader != null ? ", redirect to: " + locationHeader : "") +
                                ", body: " + responseBody.substring(0, substrLen));
                    }

                    // Parse session token from response
                    JsonNode jsonNode = objectMapper.readTree(responseBody);
                    logger.info("Betfair loginStatus response: {}", jsonNode.get("loginStatus").asText());

                    if (!jsonNode.has("sessionToken")) {
                        throw new RuntimeException(
                                "No sessionToken in response: " + responseBody.substring(0, substrLen));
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

    public SSLContext createSSLContext() throws Exception {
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

    public String buildRequest(String method, JsonNode params) {
        // Build JSON-RPC request for Betfair API
        return String.format(
                "[{\"jsonrpc\":\"2.0\",\"method\":\"SportsAPING/v1.0/%s\",\"params\":%s,\"id\":1}]",
                method,
                params.toString());
    }

}
