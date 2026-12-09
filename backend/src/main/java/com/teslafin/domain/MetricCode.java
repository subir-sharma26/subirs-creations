package com.teslafin.domain;

/**
 * Canonical financial metric codes stored in PostgreSQL and exposed to deterministic calculations and AI tools.
 */
public enum MetricCode {
    REVENUE("Total Revenue", "USD"),
    COGS("Cost of Revenue", "USD"),
    GROSS_PROFIT("Gross Profit", "USD"),
    OPERATING_EXPENSES("Operating Expenses", "USD"),
    EBIT("Operating Income (EBIT)", "USD"),
    DA("Depreciation & Amortization", "USD"),
    EBITDA("EBITDA (EBIT + D&A)", "USD"),
    NET_INCOME("Net Income", "USD"),
    EPS_DILUTED("Diluted EPS", "USD/share"),
    OPERATING_CASH_FLOW("Operating Cash Flow", "USD"),
    CAPEX("Capital Expenditures", "USD"),
    FREE_CASH_FLOW("Free Cash Flow", "USD");

    private final String label;
    private final String defaultUnit;

    MetricCode(String label, String defaultUnit) {
        this.label = label;
        this.defaultUnit = defaultUnit;
    }

    public String getLabel() {
        return label;
    }

    public String getDefaultUnit() {
        return defaultUnit;
    }
}
