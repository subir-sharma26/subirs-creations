package com.teslafin.finance.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record ForecastRequest(
        Integer baseYear,
        @NotNull(message = "year1GrowthPct is required")
        @DecimalMin(value = "-90.0", message = "Growth cannot be less than -90%")
        @DecimalMax(value = "500.0", message = "Growth cannot exceed 500%")
        Double year1GrowthPct,
        @DecimalMin(value = "-90.0", message = "Growth cannot be less than -90%")
        @DecimalMax(value = "500.0", message = "Growth cannot exceed 500%")
        Double year2GrowthPct,
        Integer ebitMarginDeltaBps
) {
}
