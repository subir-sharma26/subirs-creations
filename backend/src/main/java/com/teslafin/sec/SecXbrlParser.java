package com.teslafin.sec;

import com.fasterxml.jackson.databind.JsonNode;
import com.teslafin.domain.CalculationType;
import com.teslafin.domain.MetricCode;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Deterministic parser for SEC EDGAR submissions and XBRL companyfacts JSON.
 */
@Component
public class SecXbrlParser {

    public record ParsedFiling(
            String cik,
            String accessionNumber,
            String formType,
            LocalDate filingDate,
            LocalDate reportDate,
            int fiscalYear,
            String fiscalPeriod,
            String primaryDocument,
            String sourceUrl
    ) {
    }

    public record ParsedMetricFact(
            int fiscalYear,
            String fiscalPeriod,
            MetricCode metricCode,
            BigDecimal valueAmount,
            String unit,
            String xbrlTag,
            CalculationType calculationType,
            LocalDate periodStart,
            LocalDate periodEnd,
            LocalDate filedDate,
            String accessionNumber
    ) {
    }

    private static final Map<MetricCode, List<String>> TAG_CANDIDATES = Map.ofEntries(
            Map.entry(MetricCode.REVENUE, List.of(
                    "RevenueFromContractWithCustomerExcludingAssessedTax",
                    "Revenues",
                    "SalesRevenueNet"
            )),
            Map.entry(MetricCode.COGS, List.of(
                    "CostOfGoodsAndServicesSold",
                    "CostOfRevenue",
                    "CostOfGoodsSold"
            )),
            Map.entry(MetricCode.GROSS_PROFIT, List.of("GrossProfit")),
            Map.entry(MetricCode.OPERATING_EXPENSES, List.of("OperatingExpenses")),
            Map.entry(MetricCode.EBIT, List.of("OperatingIncomeLoss")),
            Map.entry(MetricCode.DA, List.of(
                    "DepreciationDepletionAndAmortization",
                    "DepreciationAndAmortization",
                    "Depreciation"
            )),
            Map.entry(MetricCode.NET_INCOME, List.of("NetIncomeLoss", "ProfitLoss")),
            Map.entry(MetricCode.EPS_DILUTED, List.of("EarningsPerShareDiluted")),
            Map.entry(MetricCode.OPERATING_CASH_FLOW, List.of(
                    "NetCashProvidedByUsedInOperatingActivities",
                    "NetCashProvidedByUsedInOperatingActivitiesContinuingOperations"
            )),
            Map.entry(MetricCode.CAPEX, List.of(
                    "PaymentsToAcquirePropertyPlantAndEquipment",
                    "CapitalExpendituresIncurredButNotYetPaid"
            ))
    );

    public List<ParsedFiling> parseRecentFilings(JsonNode submissionsRoot, String cik, String archiveBaseUrl, int limit) {
        JsonNode recent = submissionsRoot.path("filings").path("recent");
        if (recent.isMissingNode() || !recent.has("form")) {
            return List.of();
        }

        String numericCik = cik.replaceFirst("^0+(?!$)", "");
        JsonNode forms = recent.path("form");
        JsonNode accessions = recent.path("accessionNumber");
        JsonNode filingDates = recent.path("filingDate");
        JsonNode reportDates = recent.path("reportDate");
        JsonNode primaryDocs = recent.path("primaryDocument");

        List<ParsedFiling> results = new ArrayList<>();
        for (int i = 0; i < forms.size() && results.size() < limit; i++) {
            String form = forms.get(i).asText("");
            if (!"10-K".equalsIgnoreCase(form) && !"10-Q".equalsIgnoreCase(form)) {
                continue;
            }
            String accession = accessions.path(i).asText("");
            String filingDateStr = filingDates.path(i).asText("");
            String reportDateStr = reportDates.path(i).asText("");
            String primaryDoc = primaryDocs.path(i).asText("");
            if (accession.isBlank() || filingDateStr.isBlank() || primaryDoc.isBlank()) {
                continue;
            }

            LocalDate filingDate = LocalDate.parse(filingDateStr);
            LocalDate reportDate = reportDateStr.isBlank() ? filingDate : LocalDate.parse(reportDateStr);
            int fiscalYear = reportDate.getYear();
            String fiscalPeriod = "10-K".equalsIgnoreCase(form) ? "FY" : deriveQuarter(reportDate);
            String accessionNoDashes = accession.replace("-", "");
            String sourceUrl = String.format("%s/%s/%s/%s", archiveBaseUrl, numericCik, accessionNoDashes, primaryDoc);

            results.add(new ParsedFiling(
                    cik,
                    accession,
                    form.toUpperCase(Locale.ROOT),
                    filingDate,
                    reportDate,
                    fiscalYear,
                    fiscalPeriod,
                    primaryDoc,
                    sourceUrl
            ));
        }
        return results;
    }

    public List<ParsedMetricFact> parseAnnualMetrics(JsonNode companyFactsRoot) {
        JsonNode usGaap = companyFactsRoot.path("facts").path("us-gaap");
        if (usGaap.isMissingNode()) {
            return List.of();
        }

        // Key: (fiscalYear, metricCode) -> latest/highest-priority fact
        Map<String, ParsedMetricFact> collected = new HashMap<>();

        for (Map.Entry<MetricCode, List<String>> entry : TAG_CANDIDATES.entrySet()) {
            MetricCode metricCode = entry.getKey();
            String expectedUnit = metricCode == MetricCode.EPS_DILUTED ? "USD/shares" : "USD";

            for (String tag : entry.getValue()) {
                JsonNode tagNode = usGaap.path(tag);
                if (tagNode.isMissingNode()) {
                    continue;
                }
                JsonNode unitArray = tagNode.path("units").path(expectedUnit);
                if (!unitArray.isArray() && metricCode == MetricCode.EPS_DILUTED) {
                    unitArray = tagNode.path("units").path("USD/share");
                }
                if (!unitArray.isArray()) {
                    continue;
                }

                for (JsonNode fact : unitArray) {
                    String form = fact.path("form").asText("");
                    if (!"10-K".equalsIgnoreCase(form)) {
                        continue;
                    }
                    String startStr = fact.path("start").asText("");
                    String endStr = fact.path("end").asText("");
                    String filedStr = fact.path("filed").asText("");
                    if (startStr.isBlank() || endStr.isBlank() || filedStr.isBlank() || !fact.has("val")) {
                        continue;
                    }

                    LocalDate start = LocalDate.parse(startStr);
                    LocalDate end = LocalDate.parse(endStr);
                    long days = ChronoUnit.DAYS.between(start, end);
                    // Only full fiscal-year durations (~350-375 days)
                    if (days < 350 || days > 375) {
                        continue;
                    }

                    int fiscalYear = end.getYear();
                    LocalDate filed = LocalDate.parse(filedStr);
                    BigDecimal val = fact.path("val").decimalValue();
                    String accn = fact.path("accn").asText("");
                    String key = fiscalYear + ":" + metricCode.name();

                    ParsedMetricFact candidate = new ParsedMetricFact(
                            fiscalYear,
                            "FY",
                            metricCode,
                            val,
                            metricCode.getDefaultUnit(),
                            tag,
                            CalculationType.REPORTED,
                            start,
                            end,
                            filed,
                            accn
                    );

                    ParsedMetricFact existing = collected.get(key);
                    if (existing == null || filed.isAfter(existing.filedDate())) {
                        collected.put(key, candidate);
                    }
                }
            }
        }

        // Deterministically derive missing Gross Profit, EBITDA (EBIT + D&A), and Free Cash Flow
        Set<Integer> years = new TreeSet<>();
        collected.values().forEach(m -> years.add(m.fiscalYear()));

        for (Integer year : years) {
            ParsedMetricFact rev = collected.get(year + ":" + MetricCode.REVENUE.name());
            ParsedMetricFact cogs = collected.get(year + ":" + MetricCode.COGS.name());
            if (!collected.containsKey(year + ":" + MetricCode.GROSS_PROFIT.name()) && rev != null && cogs != null) {
                collected.put(year + ":" + MetricCode.GROSS_PROFIT.name(), new ParsedMetricFact(
                        year, "FY", MetricCode.GROSS_PROFIT,
                        rev.valueAmount().subtract(cogs.valueAmount()),
                        MetricCode.GROSS_PROFIT.getDefaultUnit(),
                        "DERIVED:REVENUE-COGS",
                        CalculationType.DERIVED_FROM_SEC_XBRL,
                        rev.periodStart(), rev.periodEnd(), rev.filedDate(), rev.accessionNumber()
                ));
            }

            ParsedMetricFact ebit = collected.get(year + ":" + MetricCode.EBIT.name());
            ParsedMetricFact da = collected.get(year + ":" + MetricCode.DA.name());
            if (ebit != null && da != null) {
                collected.put(year + ":" + MetricCode.EBITDA.name(), new ParsedMetricFact(
                        year, "FY", MetricCode.EBITDA,
                        ebit.valueAmount().add(da.valueAmount().abs()),
                        MetricCode.EBITDA.getDefaultUnit(),
                        "DERIVED:OperatingIncomeLoss+DA",
                        CalculationType.DERIVED_FROM_SEC_XBRL,
                        ebit.periodStart(), ebit.periodEnd(), ebit.filedDate(), ebit.accessionNumber()
                ));
            }

            ParsedMetricFact ocf = collected.get(year + ":" + MetricCode.OPERATING_CASH_FLOW.name());
            ParsedMetricFact capex = collected.get(year + ":" + MetricCode.CAPEX.name());
            if (ocf != null && capex != null) {
                collected.put(year + ":" + MetricCode.FREE_CASH_FLOW.name(), new ParsedMetricFact(
                        year, "FY", MetricCode.FREE_CASH_FLOW,
                        ocf.valueAmount().subtract(capex.valueAmount().abs()),
                        MetricCode.FREE_CASH_FLOW.getDefaultUnit(),
                        "DERIVED:OCF-CAPEX",
                        CalculationType.DERIVED_FROM_SEC_XBRL,
                        ocf.periodStart(), ocf.periodEnd(), ocf.filedDate(), ocf.accessionNumber()
                ));
            }
        }

        return collected.values().stream()
                .sorted(Comparator.comparingInt(ParsedMetricFact::fiscalYear)
                        .thenComparing(m -> m.metricCode().ordinal()))
                .toList();
    }

    private String deriveQuarter(LocalDate reportDate) {
        int month = reportDate.getMonthValue();
        if (month <= 4) return "Q1";
        if (month <= 7) return "Q2";
        if (month <= 10) return "Q3";
        return "Q4";
    }
}
