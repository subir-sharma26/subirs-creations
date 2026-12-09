package com.teslafin.finance;

import com.teslafin.config.SecProperties;
import com.teslafin.domain.CalculationType;
import com.teslafin.domain.FinancialMetric;
import com.teslafin.domain.MetricCode;
import com.teslafin.finance.dto.ForecastRequest;
import com.teslafin.finance.dto.ForecastResponse;
import com.teslafin.finance.dto.YoYComparisonResponse;
import com.teslafin.repository.FinancialMetricRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FinancialCalculationServiceTest {

    @Mock
    private FinancialMetricRepository metricRepo;

    private FinancialCalculationService service;

    @BeforeEach
    void setUp() {
        SecProperties props = new SecProperties(
                "0001318605", "TSLA", "Tesla, Inc.", "TestAgent/1.0",
                "https://data.sec.gov/facts", "https://data.sec.gov/sub",
                "https://www.sec.gov/Archives/edgar/data", 3, 150L
        );
        service = new FinancialCalculationService(metricRepo, props);
    }

    @Test
    void compareYoY_calculatesExactPositiveGrowth() {
        when(metricRepo.findDistinctFiscalYearsByPeriod("FY")).thenReturn(List.of(2023, 2024));
        when(metricRepo.findByFiscalYearAndFiscalPeriodAndMetricCode(2023, "FY", MetricCode.REVENUE))
                .thenReturn(Optional.of(metric(2023, MetricCode.REVENUE, "100.00")));
        when(metricRepo.findByFiscalYearAndFiscalPeriodAndMetricCode(2024, "FY", MetricCode.REVENUE))
                .thenReturn(Optional.of(metric(2024, MetricCode.REVENUE, "105.00")));

        YoYComparisonResponse res = service.compareYoY("REVENUE", 2024);

        assertThat(res.previousYear()).isEqualTo(2023);
        assertThat(res.currentYear()).isEqualTo(2024);
        assertThat(res.percentageChange()).isEqualByComparingTo("5.00");
        assertThat(res.formattedChange()).isEqualTo("+5.00% growth");
        assertThat(res.direction()).isEqualTo("UP");
    }

    @Test
    void compareYoY_calculatesExactNegativeDecline() {
        when(metricRepo.findDistinctFiscalYearsByPeriod("FY")).thenReturn(List.of(2023, 2024));
        when(metricRepo.findByFiscalYearAndFiscalPeriodAndMetricCode(2023, "FY", MetricCode.EBIT))
                .thenReturn(Optional.of(metric(2023, MetricCode.EBIT, "100.00")));
        when(metricRepo.findByFiscalYearAndFiscalPeriodAndMetricCode(2024, "FY", MetricCode.EBIT))
                .thenReturn(Optional.of(metric(2024, MetricCode.EBIT, "96.00")));

        YoYComparisonResponse res = service.compareYoY("EBIT", 2024);

        assertThat(res.percentageChange()).isEqualByComparingTo("-4.00");
        assertThat(res.formattedChange()).isEqualTo("-4.00% decline");
        assertThat(res.direction()).isEqualTo("DOWN");
    }

    @Test
    void compareYoY_handlesZeroDenominatorSafely() {
        when(metricRepo.findDistinctFiscalYearsByPeriod("FY")).thenReturn(List.of(2023, 2024));
        when(metricRepo.findByFiscalYearAndFiscalPeriodAndMetricCode(2023, "FY", MetricCode.NET_INCOME))
                .thenReturn(Optional.of(metric(2023, MetricCode.NET_INCOME, "0.00")));
        when(metricRepo.findByFiscalYearAndFiscalPeriodAndMetricCode(2024, "FY", MetricCode.NET_INCOME))
                .thenReturn(Optional.of(metric(2024, MetricCode.NET_INCOME, "50.00")));

        YoYComparisonResponse res = service.compareYoY("NET_INCOME", 2024);

        assertThat(res.percentageChange()).isNull();
        assertThat(res.formattedChange()).contains("N/A");
    }

    @Test
    void projectScenario_computesTenPercentGrowthAcrossEbitAndEbitda() {
        when(metricRepo.findDistinctFiscalYearsByPeriod("FY")).thenReturn(List.of(2024));
        when(metricRepo.findByFiscalPeriodAndFiscalYearBetweenOrderByFiscalYearAsc("FY", 2024, 2024))
                .thenReturn(List.of(
                        metric(2024, MetricCode.REVENUE, "1000.00"),
                        metric(2024, MetricCode.GROSS_PROFIT, "200.00"),
                        metric(2024, MetricCode.EBIT, "100.00"),
                        metric(2024, MetricCode.DA, "50.00"),
                        metric(2024, MetricCode.EBITDA, "150.00"),
                        metric(2024, MetricCode.NET_INCOME, "80.00")
                ));

        ForecastResponse res = service.projectScenario(new ForecastRequest(2024, 10.0, 10.0, 0));

        assertThat(res.baseYear()).isEqualTo(2024);
        assertThat(res.year1()).isEqualTo(2025);
        assertThat(res.year2()).isEqualTo(2026);

        var revRow = res.rows().stream().filter(r -> r.metricCode().equals("REVENUE")).findFirst().orElseThrow();
        var ebitRow = res.rows().stream().filter(r -> r.metricCode().equals("EBIT")).findFirst().orElseThrow();
        var ebitdaRow = res.rows().stream().filter(r -> r.metricCode().equals("EBITDA")).findFirst().orElseThrow();

        assertThat(revRow.year1Value()).isEqualByComparingTo("1100.00");
        assertThat(revRow.year2Value()).isEqualByComparingTo("1210.00");
        assertThat(ebitRow.year1Value()).isEqualByComparingTo("110.00");
        assertThat(ebitRow.year2Value()).isEqualByComparingTo("121.00");
        assertThat(ebitdaRow.year1Value()).isEqualByComparingTo("165.00");
        assertThat(ebitdaRow.year2Value()).isEqualByComparingTo("181.50");
    }

    private FinancialMetric metric(int year, MetricCode code, String amount) {
        FinancialMetric m = new FinancialMetric();
        m.setFiscalYear(year);
        m.setFiscalPeriod("FY");
        m.setMetricCode(code);
        m.setMetricLabel(code.getLabel());
        m.setValueAmount(new BigDecimal(amount));
        m.setUnit(code.getDefaultUnit());
        m.setXbrlTag("TestTag");
        m.setCalculationType(CalculationType.REPORTED);
        m.setSourceUrl("https://www.sec.gov/test/" + year);
        return m;
    }
}
