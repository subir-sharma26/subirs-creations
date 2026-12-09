package com.teslafin.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "financial_metrics", uniqueConstraints = {
        @UniqueConstraint(name = "uq_metric_period", columnNames = {"fiscal_year", "fiscal_period", "metric_code"})
})
public class FinancialMetric {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "filing_id")
    private FilingMetadata filing;

    @Column(name = "fiscal_year", nullable = false)
    private Integer fiscalYear;

    @Column(name = "fiscal_period", nullable = false, length = 8)
    private String fiscalPeriod;

    @Enumerated(EnumType.STRING)
    @Column(name = "metric_code", nullable = false, length = 48)
    private MetricCode metricCode;

    @Column(name = "metric_label", nullable = false, length = 128)
    private String metricLabel;

    @Column(name = "value_amount", nullable = false, precision = 20, scale = 4)
    private BigDecimal valueAmount;

    @Column(nullable = false, length = 24)
    private String unit;

    @Column(name = "xbrl_tag", nullable = false, length = 128)
    private String xbrlTag;

    @Enumerated(EnumType.STRING)
    @Column(name = "calculation_type", nullable = false, length = 24)
    private CalculationType calculationType;

    @Column(name = "period_start")
    private LocalDate periodStart;

    @Column(name = "period_end")
    private LocalDate periodEnd;

    @Column(name = "source_url", length = 512)
    private String sourceUrl;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() {
        return id;
    }

    public FilingMetadata getFiling() {
        return filing;
    }

    public void setFiling(FilingMetadata filing) {
        this.filing = filing;
    }

    public Integer getFiscalYear() {
        return fiscalYear;
    }

    public void setFiscalYear(Integer fiscalYear) {
        this.fiscalYear = fiscalYear;
    }

    public String getFiscalPeriod() {
        return fiscalPeriod;
    }

    public void setFiscalPeriod(String fiscalPeriod) {
        this.fiscalPeriod = fiscalPeriod;
    }

    public MetricCode getMetricCode() {
        return metricCode;
    }

    public void setMetricCode(MetricCode metricCode) {
        this.metricCode = metricCode;
    }

    public String getMetricLabel() {
        return metricLabel;
    }

    public void setMetricLabel(String metricLabel) {
        this.metricLabel = metricLabel;
    }

    public BigDecimal getValueAmount() {
        return valueAmount;
    }

    public void setValueAmount(BigDecimal valueAmount) {
        this.valueAmount = valueAmount;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public String getXbrlTag() {
        return xbrlTag;
    }

    public void setXbrlTag(String xbrlTag) {
        this.xbrlTag = xbrlTag;
    }

    public CalculationType getCalculationType() {
        return calculationType;
    }

    public void setCalculationType(CalculationType calculationType) {
        this.calculationType = calculationType;
    }

    public LocalDate getPeriodStart() {
        return periodStart;
    }

    public void setPeriodStart(LocalDate periodStart) {
        this.periodStart = periodStart;
    }

    public LocalDate getPeriodEnd() {
        return periodEnd;
    }

    public void setPeriodEnd(LocalDate periodEnd) {
        this.periodEnd = periodEnd;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public void setSourceUrl(String sourceUrl) {
        this.sourceUrl = sourceUrl;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
