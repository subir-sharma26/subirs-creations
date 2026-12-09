package com.teslafin.sec;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teslafin.config.SecProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class SecEdgarClient {

    private static final Logger log = LoggerFactory.getLogger(SecEdgarClient.class);

    private final RestClient restClient;
    private final SecProperties properties;
    private final ObjectMapper objectMapper;
    private long lastRequestEpochMs = 0L;

    public SecEdgarClient(RestClient.Builder builder, SecProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.restClient = builder
                .defaultHeader(HttpHeaders.USER_AGENT, properties.userAgent())
                .defaultHeader(HttpHeaders.ACCEPT_ENCODING, "identity")
                .build();
    }

    public JsonNode fetchCompanyFacts() {
        log.info("Fetching SEC EDGAR companyfacts from {}", properties.companyFactsUrl());
        String json = getWithRateLimit(properties.companyFactsUrl());
        try {
            return objectMapper.readTree(json);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to parse SEC companyfacts JSON", ex);
        }
    }

    public JsonNode fetchSubmissions() {
        log.info("Fetching SEC EDGAR submissions from {}", properties.submissionsUrl());
        String json = getWithRateLimit(properties.submissionsUrl());
        try {
            return objectMapper.readTree(json);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to parse SEC submissions JSON", ex);
        }
    }

    public String fetchFilingDocument(String sourceUrl) {
        log.info("Fetching SEC EDGAR filing narrative from {}", sourceUrl);
        return getWithRateLimit(sourceUrl);
    }

    private synchronized String getWithRateLimit(String url) {
        long now = System.currentTimeMillis();
        long elapsed = now - lastRequestEpochMs;
        long minInterval = Math.max(100L, properties.minRequestIntervalMs());
        if (elapsed < minInterval) {
            try {
                Thread.sleep(minInterval - elapsed);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted during SEC rate-limit wait", ie);
            }
        }
        lastRequestEpochMs = System.currentTimeMillis();
        return restClient.get()
                .uri(url)
                .retrieve()
                .body(String.class);
    }
}
