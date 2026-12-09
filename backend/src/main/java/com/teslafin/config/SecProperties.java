package com.teslafin.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.sec")
public record SecProperties(
        String cik,
        String ticker,
        String companyName,
        String userAgent,
        String companyFactsUrl,
        String submissionsUrl,
        String archiveBaseUrl,
        int maxFilingsToEmbed,
        long minRequestIntervalMs
) {
}
