package com.teslafin.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "ingestion_audit")
public class IngestionAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 16)
    private String ticker;

    @Column(nullable = false, length = 24)
    private String status;

    @Column(name = "filings_processed", nullable = false)
    private int filingsProcessed;

    @Column(name = "metrics_upserted", nullable = false)
    private int metricsUpserted;

    @Column(name = "chunks_embedded", nullable = false)
    private int chunksEmbedded;

    @Column(columnDefinition = "TEXT")
    private String message;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt = Instant.now();

    @Column(name = "completed_at")
    private Instant completedAt;

    public Long getId() {
        return id;
    }

    public String getTicker() {
        return ticker;
    }

    public void setTicker(String ticker) {
        this.ticker = ticker;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public int getFilingsProcessed() {
        return filingsProcessed;
    }

    public void setFilingsProcessed(int filingsProcessed) {
        this.filingsProcessed = filingsProcessed;
    }

    public int getMetricsUpserted() {
        return metricsUpserted;
    }

    public void setMetricsUpserted(int metricsUpserted) {
        this.metricsUpserted = metricsUpserted;
    }

    public int getChunksEmbedded() {
        return chunksEmbedded;
    }

    public void setChunksEmbedded(int chunksEmbedded) {
        this.chunksEmbedded = chunksEmbedded;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Instant startedAt) {
        this.startedAt = startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }
}
