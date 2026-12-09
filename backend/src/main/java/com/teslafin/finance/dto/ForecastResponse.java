package com.teslafin.finance.dto;

import java.math.BigDecimal;
import java.util.List;

public record ForecastResponse(
        int baseYear,
        int year1,
        int year2,
        BigDecimal year1GrowthPct,
        BigDecimal year2GrowthPct,
        int ebitMarginDeltaBps,
        String assumptionsSummary,
        List<ForecastRow> rows
) {
    public record ForecastRow(
            String metricCode,
            String metricLabel,
            String unit,
            BigDecimal baseValue,
            BigDecimal year1Value,
            BigDecimal year2Value,
            BigDecimal year1Delta,
            BigDecimal year2Delta,
            BigDecimal year1GrowthPct,
            BigDecimal year2GrowthPct,
            BigDecimal baseMarginOfRevenuePct,
            BigDecimal year1MarginOfRevenuePct,
            BigDecimal year2MarginOfRevenuePct
    ) {
    }
}
