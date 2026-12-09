package com.teslafin.finance.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record FinancialStatementResponse(
        String ticker,
        String companyName,
        String fiscalPeriod,
        List<Integer> years,
        List<StatementRow> rows
) {
    public record StatementRow(
            String metricCode,
            String metricLabel,
            String unit,
            String calculationType,
            Map<Integer, BigDecimal> valuesByYear,
            Map<Integer, YoYBadge> yoyByYear,
            Map<Integer, String> citationsByYear
    ) {
    }

    public record YoYBadge(
            BigDecimal percentageChange,
            String formattedText,
            String direction
    ) {
    }
}
