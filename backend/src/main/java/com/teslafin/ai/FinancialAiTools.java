package com.teslafin.ai;

import com.teslafin.finance.FinancialCalculationService;
import com.teslafin.finance.dto.ChatDtos.Citation;
import com.teslafin.finance.dto.ChatDtos.TablePayload;
import com.teslafin.finance.dto.FinancialStatementResponse;
import com.teslafin.finance.dto.ForecastRequest;
import com.teslafin.finance.dto.ForecastResponse;
import com.teslafin.finance.dto.YoYComparisonResponse;
import com.teslafin.ingestion.FinancialIngestionService;
import org.springframework.ai.document.Document;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Spring AI deterministic tools exposed to the LLM.
 * Every numeric comparison, table, and projection is computed in Java from PostgreSQL SEC data.
 */
@Component
public class FinancialAiTools {

    private static final BigDecimal BILLION = new BigDecimal("1000000000");

    private final FinancialCalculationService calculationService;
    private final FinancialIngestionService ingestionService;

    public FinancialAiTools(
            FinancialCalculationService calculationService,
            FinancialIngestionService ingestionService
    ) {
        this.calculationService = calculationService;
        this.ingestionService = ingestionService;
    }

    @Tool(description = "Fetch Tesla's official annual financial statement metrics (Revenue, Gross Profit, EBIT, D&A, EBITDA, Net Income, EPS, Free Cash Flow) across fiscal years from PostgreSQL SEC records.")
    public FinancialStatementResponse getAnnualFinancialMetrics(
            @ToolParam(description = "Optional start fiscal year, e.g. 2021") Integer startYear,
            @ToolParam(description = "Optional end fiscal year, e.g. 2024") Integer endYear
    ) {
        long t0 = System.currentTimeMillis();
        FinancialStatementResponse response = calculationService.getAnnualStatements(startYear, endYear);

        if (!response.years().isEmpty()) {
            List<String> cols = new ArrayList<>();
            cols.add("Metric");
            response.years().forEach(y -> cols.add("FY" + y));

            List<List<String>> rows = new ArrayList<>();
            for (FinancialStatementResponse.StatementRow r : response.rows()) {
                List<String> row = new ArrayList<>();
                row.add(r.metricLabel());
                for (Integer y : response.years()) {
                    BigDecimal val = r.valuesByYear().get(y);
                    FinancialStatementResponse.YoYBadge badge = r.yoyByYear().get(y);
                    String formattedVal = formatValue(val, r.unit());
                    if (badge != null) {
                        formattedVal += " (" + badge.formattedText() + ")";
                    }
                    row.add(formattedVal);

                    String url = r.citationsByYear().get(y);
                    if (url != null) {
                        ChatExecutionContext.addCitation(new Citation("Tesla SEC 10-K FY" + y, url, y, "SEC_XBRL"));
                    }
                }
                rows.add(row);
            }
            ChatExecutionContext.addTable(new TablePayload("Tesla Historical Annual Financials", cols, rows));
        }

        ChatExecutionContext.addStep(
                "postgres_statements",
                "PostgreSQL Financial Query",
                "SUCCESS",
                "Loaded " + response.rows().size() + " metrics across years " + response.years(),
                System.currentTimeMillis() - t0
        );
        return response;
    }

    @Tool(description = "Compare a specific Tesla financial metric year-over-year (e.g. REVENUE, EBIT, EBITDA, NET_INCOME, GROSS_PROFIT, FREE_CASH_FLOW) returning both years' exact values, dollar difference, and signed percentage growth like +5.00% growth or -4.00% decline.")
    public YoYComparisonResponse compareMetricYearOverYear(
            @ToolParam(description = "Metric code: REVENUE, GROSS_PROFIT, EBIT, DA, EBITDA, NET_INCOME, EPS_DILUTED, or FREE_CASH_FLOW") String metricCode,
            @ToolParam(description = "Target fiscal year to compare against the previous year (optional, defaults to latest available year)") Integer year
    ) {
        long t0 = System.currentTimeMillis();
        YoYComparisonResponse cmp = calculationService.compareYoY(metricCode, year);

        ChatExecutionContext.addTable(new TablePayload(
                cmp.metricLabel() + " Year-over-Year Comparison",
                List.of("Metric", "FY" + cmp.previousYear(), "FY" + cmp.currentYear(), "YoY Delta", "YoY % Change"),
                List.of(List.of(
                        cmp.metricLabel(),
                        formatValue(cmp.previousValue(), cmp.unit()),
                        formatValue(cmp.currentValue(), cmp.unit()),
                        formatValue(cmp.absoluteDelta(), cmp.unit()),
                        cmp.formattedChange()
                ))
        ));

        ChatExecutionContext.addCitation(new Citation("Tesla SEC 10-K FY" + cmp.previousYear(), cmp.previousCitationUrl(), cmp.previousYear(), "SEC_XBRL"));
        ChatExecutionContext.addCitation(new Citation("Tesla SEC 10-K FY" + cmp.currentYear(), cmp.currentCitationUrl(), cmp.currentYear(), "SEC_XBRL"));

        ChatExecutionContext.addStep(
                "yoy_math_engine",
                "Deterministic YoY Engine",
                "SUCCESS",
                String.format("%s FY%d vs FY%d -> %s", cmp.metricCode(), cmp.currentYear(), cmp.previousYear(), cmp.formattedChange()),
                System.currentTimeMillis() - t0
        );
        return cmp;
    }

    @Tool(description = "Simulate what Tesla's key indicator accounts (Revenue, Gross Profit, EBIT, D&A, EBITDA, Net Income) will look like for next year and the year after next given user growth rate assumptions like 10%.")
    public ForecastResponse simulateGrowthForecast(
            @ToolParam(description = "Next year revenue growth percentage, e.g. 10.0 for +10%") double year1GrowthPct,
            @ToolParam(description = "Year after next (Year +2) revenue growth percentage, defaults to year1GrowthPct if null") Double year2GrowthPct,
            @ToolParam(description = "Optional annual EBIT/Net Margin shift in basis points (e.g. 50 for +0.50%), defaults to 0") Integer ebitMarginDeltaBps
    ) {
        long t0 = System.currentTimeMillis();
        ForecastResponse forecast = calculationService.projectScenario(
                new ForecastRequest(null, year1GrowthPct, year2GrowthPct, ebitMarginDeltaBps)
        );

        List<List<String>> rows = new ArrayList<>();
        for (ForecastResponse.ForecastRow r : forecast.rows()) {
            rows.add(List.of(
                    r.metricLabel(),
                    formatValue(r.baseValue(), r.unit()),
                    formatValue(r.year1Value(), r.unit()) + " (" + r.year1MarginOfRevenuePct() + "% margin)",
                    formatValue(r.year2Value(), r.unit()) + " (" + r.year2MarginOfRevenuePct() + "% margin)"
            ));
        }
        ChatExecutionContext.addTable(new TablePayload(
                String.format("What-If Forecast (%+.1f%% / %+.1f%% Growth)", forecast.year1GrowthPct(), forecast.year2GrowthPct()),
                List.of("Indicator Account", "Base FY" + forecast.baseYear(), "Projected FY" + forecast.year1(), "Projected FY" + forecast.year2()),
                rows
        ));

        ChatExecutionContext.addStep(
                "forecast_engine",
                "What-If EBIT/EBITDA Simulator",
                "SUCCESS",
                forecast.assumptionsSummary(),
                System.currentTimeMillis() - t0
        );
        return forecast;
    }

    @Tool(description = "Search Tesla's 10-K / 10-Q SEC filing narrative chunks stored in pgvector for qualitative explanations, risks, business drivers, and management commentary.")
    public List<String> searchSecFilingNarratives(
            @ToolParam(description = "Semantic search query describing what to look up in Tesla's SEC filings") String query,
            @ToolParam(description = "Optional fiscal year filter") Integer fiscalYear
    ) {
        long t0 = System.currentTimeMillis();
        List<Document> docs = ingestionService.searchNarratives(query, fiscalYear, 4);
        List<String> snippets = new ArrayList<>();
        for (Document doc : docs) {
            Object urlObj = doc.getMetadata().get("source_url");
            Object fyObj = doc.getMetadata().get("fiscal_year");
            Object formObj = doc.getMetadata().get("form_type");
            String url = urlObj != null ? urlObj.toString() : null;
            Integer fy = fyObj instanceof Number n ? n.intValue() : null;
            String form = formObj != null ? formObj.toString() : "SEC Filing";
            if (url != null) {
                ChatExecutionContext.addCitation(new Citation("Tesla " + form + (fy != null ? " FY" + fy : ""), url, fy, "PGVECTOR_RAG"));
            }
            snippets.add(String.format("[%s FY%s | %s]: %s", form, fy, url, doc.getText()));
        }

        ChatExecutionContext.addStep(
                "pgvector_rag",
                "pgvector Semantic RAG",
                docs.isEmpty() ? "SKIPPED" : "SUCCESS",
                docs.isEmpty()
                        ? "No matching narrative chunks found (or LLM_API_KEY embeddings not synced yet)"
                        : "Retrieved " + docs.size() + " grounded 10-K/10-Q narrative chunks",
                System.currentTimeMillis() - t0
        );
        return snippets;
    }

    private String formatValue(BigDecimal value, String unit) {
        if (value == null) return "N/A";
        if ("USD/share".equalsIgnoreCase(unit)) {
            return "$" + value.setScale(2, RoundingMode.HALF_UP).toPlainString();
        }
        if (value.abs().compareTo(BILLION) >= 0) {
            return "$" + value.divide(BILLION, 2, RoundingMode.HALF_UP).toPlainString() + "B";
        }
        return "$" + value.divide(new BigDecimal("1000000"), 2, RoundingMode.HALF_UP).toPlainString() + "M";
    }
}
