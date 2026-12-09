package com.teslafin.repository;

import com.teslafin.domain.FinancialMetric;
import com.teslafin.domain.MetricCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface FinancialMetricRepository extends JpaRepository<FinancialMetric, Long> {

    Optional<FinancialMetric> findByFiscalYearAndFiscalPeriodAndMetricCode(
            Integer fiscalYear,
            String fiscalPeriod,
            MetricCode metricCode
    );

    List<FinancialMetric> findByFiscalPeriodAndFiscalYearBetweenOrderByFiscalYearAsc(
            String fiscalPeriod,
            Integer startYear,
            Integer endYear
    );

    List<FinancialMetric> findByFiscalPeriodOrderByFiscalYearAsc(String fiscalPeriod);

    @Query("SELECT DISTINCT f.fiscalYear FROM FinancialMetric f WHERE f.fiscalPeriod = :period ORDER BY f.fiscalYear ASC")
    List<Integer> findDistinctFiscalYearsByPeriod(String period);
}
