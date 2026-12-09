package com.teslafin.finance;

import com.teslafin.config.SecProperties;
import com.teslafin.domain.FinancialMetric;
import com.teslafin.domain.MetricCode;
import com.teslafin.finance.dto.FinancialStatementResponse;
import com.teslafin.finance.dto.FinancialStatementResponse.StatementRow;
import com.teslafin.finance.dto.FinancialStatementResponse.YoYBadge;
import com.teslafin.finance.dto.ForecastRequest;
import com.teslafin.finance.dto.ForecastResponse;
import com.teslafin.finance.dto.ForecastResponse.ForecastRow;
import com.teslafin.finance.dto.YoYComparisonResponse;
import com.teslafin.repository.FinancialMetricRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/**
 * Pure deterministic BigDecimal calculation engine.
 * Guarantees 100% numeric accuracy for YoY comparisons and what-if EBIT/EBITDA forecasts.
 */
@Service
@Transactional(readOnly = true)
public class FinancialCalculationService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal TEN_THOUSAND = new BigDecimal("10000");

    private final FinancialMetricRepository metricRepo;
    private final SecProperties secProperties;

    public FinancialCalculationService(FinancialMetricRepository metricRepo, SecProperties secProperties) {
        this.metricRepo = metricRepo;
        this.secProperties = secProperties;
    }

    public FinancialStatementResponse getAnnualStatements(Integer startYear, Integer endYear) {
        List<Integer> allYears = metricRepo.findDistinctFiscalYearsByPeriod("FY");
        if (allYears.isEmpty()) {
            return new FinancialStatementResponse(
                    secProperties.ticker(),
                    secProperties.companyName(),
                    "FY",
                    List.of(),
                    List.of()
            );
        }

        int from = startYear != null ? startYear : allYears.getFirst();
        int to = endYear != null ? endYear : allYears.getLast();

        List<FinancialMetric> metrics = metricRepo
                .findByFiscalPeriodAndFiscalYearBetweenOrderByFiscalYearAsc("FY", from, to);

        List<Integer> years = metrics.stream()
                .map(FinancialMetric::getFiscalYear)
                .distinct()
                .sorted()
                .toList();

        Map<MetricCode, Map<Integer, FinancialMetric>> byMetric = new EnumMap<>(MetricCode.class);
        for (FinancialMetric m : metrics) {
            byMetric.computeIfAbsent(m.getMetricCode(), k -> new TreeMap<>())
                    .put(m.getFiscalYear(), m);
        }

        List<StatementRow> rows = new ArrayList<>();
        for (MetricCode code : MetricCode.values()) {
            Map<Integer, FinancialMetric> yearMap = byMetric.get(code);
            if (yearMap == null || yearMap.isEmpty()) {
                continue;
            }
            Map<Integer, BigDecimal> valuesByYear = new LinkedHashMap<>();
            Map<Integer, YoYBadge> yoyByYear = new LinkedHashMap<>();
            Map<Integer, String> citationsByYear = new LinkedHashMap<>();
            String calcType = yearMap.values().iterator().next().getCalculationType().name();

            for (Integer year : years) {
                FinancialMetric curr = yearMap.get(year);
                if (curr == null) {
                    continue;
                }
                valuesByYear.put(year, curr.getValueAmount());
                citationsByYear.put(year, curr.getSourceUrl());

                FinancialMetric prev = yearMap.get(year - 1);
                if (prev != null) {
                    BigDecimal pct = calculatePctChange(prev.getValueAmount(), curr.getValueAmount());
                    if (pct != null) {
                        yoyByYear.put(year, new YoYBadge(pct, formatShortBadge(pct), resolveDirection(pct)));
                    }
                }
            }

            rows.add(new StatementRow(
                    code.name(),
                    code.getLabel(),
                    code.getDefaultUnit(),
                    calcType,
                    valuesByYear,
                    yoyByYear,
                    citationsByYear
            ));
        }

        return new FinancialStatementResponse(
                secProperties.ticker(),
                secProperties.companyName(),
                "FY",
                years,
                rows
        );
    }

    public YoYComparisonResponse compareYoY(String metricCodeStr, Integer targetYear) {
        MetricCode metricCode = parseMetricCode(metricCodeStr);
        List<Integer> availableYears = metricRepo.findDistinctFiscalYearsByPeriod("FY");
        if (availableYears.size() < 2) {
            throw new IllegalStateException("At least two fiscal years of synced Tesla SEC data are required for YoY comparison.");
        }

        int currentYear = targetYear != null ? targetYear : availableYears.getLast();
        int previousYear = currentYear - 1;

        FinancialMetric curr = metricRepo.findByFiscalYearAndFiscalPeriodAndMetricCode(currentYear, "FY", metricCode)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No SEC record found for " + metricCode.name() + " in FY" + currentYear));
        FinancialMetric prev = metricRepo.findByFiscalYearAndFiscalPeriodAndMetricCode(previousYear, "FY", metricCode)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No SEC record found for " + metricCode.name() + " in prior year FY" + previousYear));

        BigDecimal delta = curr.getValueAmount().subtract(prev.getValueAmount());
        BigDecimal pctChange = calculatePctChange(prev.getValueAmount(), curr.getValueAmount());
        String formatted = pctChange != null ? formatDetailedGrowth(pctChange) : "N/A (prior year is 0)";
        String direction = pctChange != null ? resolveDirection(pctChange) : "FLAT";

        return new YoYComparisonResponse(
                metricCode.name(),
                metricCode.getLabel(),
                metricCode.getDefaultUnit(),
                previousYear,
                prev.getValueAmount(),
                currentYear,
                curr.getValueAmount(),
                delta,
                pctChange,
                formatted,
                direction,
                prev.getSourceUrl(),
                curr.getSourceUrl()
        );
    }

    public ForecastResponse projectScenario(ForecastRequest request) {
        List<Integer> availableYears = metricRepo.findDistinctFiscalYearsByPeriod("FY");
        if (availableYears.isEmpty()) {
            throw new IllegalStateException("No Tesla SEC financial data found. Please sync SEC EDGAR data first.");
        }

        int baseYear = request.baseYear() != null ? request.baseYear() : availableYears.getLast();
        BigDecimal g1 = BigDecimal.valueOf(request.year1GrowthPct());
        BigDecimal g2 = request.year2GrowthPct() != null
                ? BigDecimal.valueOf(request.year2GrowthPct())
                : g1;
        int ebitMarginDeltaBps = request.ebitMarginDeltaBps() != null ? request.ebitMarginDeltaBps() : 0;

        Map<MetricCode, FinancialMetric> baseMetrics = loadYearMetrics(baseYear);
        FinancialMetric baseRevenueMetric = baseMetrics.get(MetricCode.REVENUE);
        if (baseRevenueMetric == null || baseRevenueMetric.getValueAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Positive base-year revenue is required for FY" + baseYear);
        }

        BigDecimal baseRev = baseRevenueMetric.getValueAmount();
        BigDecimal factor1 = BigDecimal.ONE.add(g1.divide(HUNDRED, 8, RoundingMode.HALF_UP));
        BigDecimal factor2 = BigDecimal.ONE.add(g2.divide(HUNDRED, 8, RoundingMode.HALF_UP));

        BigDecimal revY1 = baseRev.multiply(factor1).setScale(2, RoundingMode.HALF_UP);
        BigDecimal revY2 = revY1.multiply(factor2).setScale(2, RoundingMode.HALF_UP);

        BigDecimal marginShift = BigDecimal.valueOf(ebitMarginDeltaBps).divide(TEN_THOUSAND, 8, RoundingMode.HALF_UP);

        List<MetricCode> indicatorAccounts = List.of(
                MetricCode.REVENUE,
                MetricCode.GROSS_PROFIT,
                MetricCode.EBIT,
                MetricCode.DA,
                MetricCode.EBITDA,
                MetricCode.NET_INCOME
        );

        Map<MetricCode, BigDecimal> y1Values = new EnumMap<>(MetricCode.class);
        Map<MetricCode, BigDecimal> y2Values = new EnumMap<>(MetricCode.class);

        y1Values.put(MetricCode.REVENUE, revY1);
        y2Values.put(MetricCode.REVENUE, revY2);

        // Compute Gross Profit, EBIT, D&A, Net Income from exact base-year ratios
        for (MetricCode code : List.of(MetricCode.GROSS_PROFIT, MetricCode.EBIT, MetricCode.DA, MetricCode.NET_INCOME)) {
            FinancialMetric bm = baseMetrics.get(code);
            if (bm == null) {
                continue;
            }
            BigDecimal baseRatio = bm.getValueAmount().divide(baseRev, 8, RoundingMode.HALF_UP);
            BigDecimal y1Ratio = (code == MetricCode.EBIT || code == MetricCode.NET_INCOME)
                    ? baseRatio.add(marginShift)
                    : baseRatio;
            BigDecimal y2Ratio = (code == MetricCode.EBIT || code == MetricCode.NET_INCOME)
                    ? baseRatio.add(marginShift.multiply(BigDecimal.valueOf(2)))
                    : baseRatio;

            y1Values.put(code, revY1.multiply(y1Ratio).setScale(2, RoundingMode.HALF_UP));
            y2Values.put(code, revY2.multiply(y2Ratio).setScale(2, RoundingMode.HALF_UP));
        }

        // EBITDA = EBIT + D&A (exact identity preserved under sensitivity shifts!)
        if (y1Values.containsKey(MetricCode.EBIT) && y1Values.containsKey(MetricCode.DA)) {
            y1Values.put(MetricCode.EBITDA, y1Values.get(MetricCode.EBIT).add(y1Values.get(MetricCode.DA).abs()));
            y2Values.put(MetricCode.EBITDA, y2Values.get(MetricCode.EBIT).add(y2Values.get(MetricCode.DA).abs()));
        } else if (baseMetrics.containsKey(MetricCode.EBITDA)) {
            BigDecimal baseRatio = baseMetrics.get(MetricCode.EBITDA).getValueAmount().divide(baseRev, 8, RoundingMode.HALF_UP);
            y1Values.put(MetricCode.EBITDA, revY1.multiply(baseRatio.add(marginShift)).setScale(2, RoundingMode.HALF_UP));
            y2Values.put(MetricCode.EBITDA, revY2.multiply(baseRatio.add(marginShift.multiply(BigDecimal.valueOf(2)))).setScale(2, RoundingMode.HALF_UP));
        }

        List<ForecastRow> rows = new ArrayList<>();
        for (MetricCode code : indicatorAccounts) {
            FinancialMetric bm = baseMetrics.get(code);
            BigDecimal y1Val = y1Values.get(code);
            BigDecimal y2Val = y2Values.get(code);
            if (bm == null || y1Val == null || y2Val == null) {
                continue;
            }

            BigDecimal baseVal = bm.getValueAmount().setScale(2, RoundingMode.HALF_UP);
            rows.add(new ForecastRow(
                    code.name(),
                    code.getLabel(),
                    code.getDefaultUnit(),
                    baseVal,
                    y1Val,
                    y2Val,
                    y1Val.subtract(baseVal),
                    y2Val.subtract(y1Val),
                    calculatePctChange(baseVal, y1Val),
                    calculatePctChange(y1Val, y2Val),
                    marginPct(baseVal, baseRev),
                    marginPct(y1Val, revY1),
                    marginPct(y2Val, revY2)
            ));
        }

        String summary = String.format(
                "Base FY%d SEC reported baseline -> FY%d (%+.2f%% revenue growth) -> FY%d (%+.2f%% revenue growth), EBIT/Net Margin shift: %+d bps/yr; EBITDA = EBIT + D&A.",
                baseYear, baseYear + 1, g1.doubleValue(), baseYear + 2, g2.doubleValue(), ebitMarginDeltaBps
        );

        return new ForecastResponse(
                baseYear,
                baseYear + 1,
                baseYear + 2,
                g1.setScale(2, RoundingMode.HALF_UP),
                g2.setScale(2, RoundingMode.HALF_UP),
                ebitMarginDeltaBps,
                summary,
                rows
        );
    }

    public BigDecimal calculatePctChange(BigDecimal previous, BigDecimal current) {
        if (previous == null || current == null || previous.compareTo(BigDecimal.ZERO) == 0) {
            return null;
        }
        return current.subtract(previous)
                .divide(previous.abs(), 6, RoundingMode.HALF_UP)
                .multiply(HUNDRED)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public String formatDetailedGrowth(BigDecimal pct) {
        if (pct == null) return "N/A";
        int cmp = pct.compareTo(BigDecimal.ZERO);
        if (cmp > 0) return String.format("+%s%% growth", pct.toPlainString());
        if (cmp < 0) return String.format("%s%% decline", pct.toPlainString());
        return "0.00% flat";
    }

    private String formatShortBadge(BigDecimal pct) {
        int cmp = pct.compareTo(BigDecimal.ZERO);
        if (cmp > 0) return "+" + pct.toPlainString() + "%";
        return pct.toPlainString() + "%";
    }

    private String resolveDirection(BigDecimal pct) {
        int cmp = pct.compareTo(BigDecimal.ZERO);
        if (cmp > 0) return "UP";
        if (cmp < 0) return "DOWN";
        return "FLAT";
    }

    private BigDecimal marginPct(BigDecimal value, BigDecimal revenue) {
        if (revenue == null || revenue.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        return value.divide(revenue, 6, RoundingMode.HALF_UP)
                .multiply(HUNDRED)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private Map<MetricCode, FinancialMetric> loadYearMetrics(int fiscalYear) {
        List<FinancialMetric> list = metricRepo
                .findByFiscalPeriodAndFiscalYearBetweenOrderByFiscalYearAsc("FY", fiscalYear, fiscalYear);
        Map<MetricCode, FinancialMetric> map = new EnumMap<>(MetricCode.class);
        for (FinancialMetric m : list) {
            map.put(m.getMetricCode(), m);
        }
        return map;
    }

    public MetricCode parseMetricCode(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Metric code cannot be blank");
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
        return switch (normalized) {
            case "REV", "REVENUES", "TOTAL_REVENUE", "SALES" -> MetricCode.REVENUE;
            case "OPERATING_INCOME", "OPERATING_PROFIT", "EBIT" -> MetricCode.EBIT;
            case "D&A", "DEPRECIATION", "DEPRECIATION_AND_AMORTIZATION", "DA" -> MetricCode.DA;
            case "EBITDA" -> MetricCode.EBITDA;
            case "NET_PROFIT", "EARNINGS", "NET_INCOME" -> MetricCode.NET_INCOME;
            case "GROSS_PROFIT" -> MetricCode.GROSS_PROFIT;
            case "EPS", "DILUTED_EPS", "EPS_DILUTED" -> MetricCode.EPS_DILUTED;
            case "FCF", "FREE_CASH_FLOW" -> MetricCode.FREE_CASH_FLOW;
            case "OCF", "OPERATING_CASH_FLOW" -> MetricCode.OPERATING_CASH_FLOW;
            case "COGS", "COST_OF_REVENUE" -> MetricCode.COGS;
            case "OPEX", "OPERATING_EXPENSES" -> MetricCode.OPERATING_EXPENSES;
            case "CAPEX" -> MetricCode.CAPEX;
            default -> MetricCode.valueOf(normalized);
        };
    }
}
