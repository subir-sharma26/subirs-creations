package com.teslafin.finance.dto;

import java.math.BigDecimal;

public record YoYComparisonResponse(
        String metricCode,
        String metricLabel,
        String unit,
        int previousYear,
        BigDecimal previousValue,
        int currentYear,
        BigDecimal currentValue,
        BigDecimal absoluteDelta,
        BigDecimal percentageChange,
        String formattedChange,
        String direction,
        String previousCitationUrl,
        String currentCitationUrl
) {
}
