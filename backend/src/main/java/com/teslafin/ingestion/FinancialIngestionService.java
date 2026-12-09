package com.teslafin.ingestion;

import com.fasterxml.jackson.databind.JsonNode;
import com.teslafin.config.SecProperties;
import com.teslafin.domain.FilingMetadata;
import com.teslafin.domain.FinancialMetric;
import com.teslafin.domain.IngestionAudit;
import com.teslafin.repository.FilingMetadataRepository;
import com.teslafin.repository.FinancialMetricRepository;
import com.teslafin.repository.IngestionAuditRepository;
import com.teslafin.sec.SecEdgarClient;
import com.teslafin.sec.SecXbrlParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class FinancialIngestionService {

    private static final Logger log = LoggerFactory.getLogger(FinancialIngestionService.class);

    private final SecEdgarClient secEdgarClient;
    private final SecXbrlParser parser;
    private final NarrativeChunker narrativeChunker;
    private final SecProperties secProperties;
    private final FilingMetadataRepository filingRepo;
    private final FinancialMetricRepository metricRepo;
    private final IngestionAuditRepository auditRepo;
    private final VectorStore vectorStore;
    private final String configuredApiKey;

    public FinancialIngestionService(
            SecEdgarClient secEdgarClient,
            SecXbrlParser parser,
            NarrativeChunker narrativeChunker,
            SecProperties secProperties,
            FilingMetadataRepository filingRepo,
            FinancialMetricRepository metricRepo,
            IngestionAuditRepository auditRepo,
            VectorStore vectorStore,
            @Value("${app.ai.api-key-configured:}") String configuredApiKey
    ) {
        this.secEdgarClient = secEdgarClient;
        this.parser = parser;
        this.narrativeChunker = narrativeChunker;
        this.secProperties = secProperties;
        this.filingRepo = filingRepo;
        this.metricRepo = metricRepo;
        this.auditRepo = auditRepo;
        this.vectorStore = vectorStore;
        this.configuredApiKey = configuredApiKey;
    }

    @Transactional
    public IngestionAudit syncTeslaFromSec() {
        IngestionAudit audit = new IngestionAudit();
        audit.setTicker(secProperties.ticker());
        audit.setStatus("RUNNING");
        audit = auditRepo.save(audit);

        try {
            JsonNode submissions = secEdgarClient.fetchSubmissions();
            JsonNode companyFacts = secEdgarClient.fetchCompanyFacts();

            List<SecXbrlParser.ParsedFiling> parsedFilings = parser.parseRecentFilings(
                    submissions,
                    secProperties.cik(),
                    secProperties.archiveBaseUrl(),
                    12
            );

            Map<String, FilingMetadata> filingsByAccession = new LinkedHashMap<>();
            for (SecXbrlParser.ParsedFiling pf : parsedFilings) {
                FilingMetadata entity = filingRepo.findByAccessionNumber(pf.accessionNumber())
                        .orElseGet(FilingMetadata::new);
                entity.setCik(pf.cik());
                entity.setAccessionNumber(pf.accessionNumber());
                entity.setFormType(pf.formType());
                entity.setFilingDate(pf.filingDate());
                entity.setReportDate(pf.reportDate());
                entity.setFiscalYear(pf.fiscalYear());
                entity.setFiscalPeriod(pf.fiscalPeriod());
                entity.setPrimaryDocument(pf.primaryDocument());
                entity.setSourceUrl(pf.sourceUrl());
                entity.setIngestedAt(Instant.now());
                FilingMetadata saved = filingRepo.save(entity);
                filingsByAccession.put(saved.getAccessionNumber(), saved);
            }

            List<SecXbrlParser.ParsedMetricFact> facts = parser.parseAnnualMetrics(companyFacts);
            int metricsUpserted = 0;
            for (SecXbrlParser.ParsedMetricFact fact : facts) {
                FinancialMetric metric = metricRepo
                        .findByFiscalYearAndFiscalPeriodAndMetricCode(
                                fact.fiscalYear(),
                                fact.fiscalPeriod(),
                                fact.metricCode()
                        )
                        .orElseGet(FinancialMetric::new);

                FilingMetadata linkedFiling = filingsByAccession.get(fact.accessionNumber());
                metric.setFiling(linkedFiling);
                metric.setFiscalYear(fact.fiscalYear());
                metric.setFiscalPeriod(fact.fiscalPeriod());
                metric.setMetricCode(fact.metricCode());
                metric.setMetricLabel(fact.metricCode().getLabel());
                metric.setValueAmount(fact.valueAmount());
                metric.setUnit(fact.unit());
                metric.setXbrlTag(fact.xbrlTag());
                metric.setCalculationType(fact.calculationType());
                metric.setPeriodStart(fact.periodStart());
                metric.setPeriodEnd(fact.periodEnd());
                metric.setSourceUrl(linkedFiling != null ? linkedFiling.getSourceUrl() : secProperties.companyFactsUrl());
                metricRepo.save(metric);
                metricsUpserted++;
            }

            int chunksEmbedded = embedRecentNarratives(filingsByAccession.values());

            audit.setStatus("SUCCESS");
            audit.setFilingsProcessed(filingsByAccession.size());
            audit.setMetricsUpserted(metricsUpserted);
            audit.setChunksEmbedded(chunksEmbedded);
            audit.setMessage(buildAuditMessage(metricsUpserted, chunksEmbedded));
            audit.setCompletedAt(Instant.now());
            return auditRepo.save(audit);
        } catch (Exception ex) {
            log.error("Tesla SEC ingestion failed", ex);
            audit.setStatus("FAILED");
            audit.setMessage(ex.getMessage());
            audit.setCompletedAt(Instant.now());
            return auditRepo.save(audit);
        }
    }

    public List<Document> searchNarratives(String query, Integer fiscalYear, int topK) {
        if (!hasValidApiKey()) {
            return List.of();
        }
        SearchRequest.Builder builder = SearchRequest.builder()
                .query(query)
                .topK(topK)
                .similarityThreshold(0.35);
        if (fiscalYear != null) {
            builder.filterExpression("fiscal_year == " + fiscalYear);
        }
        return vectorStore.similaritySearch(builder.build());
    }

    public Optional<IngestionAudit> getLatestAudit() {
        return auditRepo.findTopByOrderByStartedAtDesc();
    }

    public boolean hasValidApiKey() {
        return configuredApiKey != null
                && !configuredApiKey.isBlank()
                && !"your-api-key-here".equalsIgnoreCase(configuredApiKey)
                && !"demo-key-not-configured".equalsIgnoreCase(configuredApiKey);
    }

    private int embedRecentNarratives(Collection<FilingMetadata> filings) {
        if (!hasValidApiKey()) {
            log.warn("LLM_API_KEY not configured; skipping pgvector narrative embeddings (structured XBRL data was saved).");
            return 0;
        }
        int embedded = 0;
        int filingCount = 0;
        for (FilingMetadata filing : filings) {
            if (!"10-K".equalsIgnoreCase(filing.getFormType())) {
                continue;
            }
            if (filingCount >= secProperties.maxFilingsToEmbed()) {
                break;
            }
            try {
                String html = secEdgarClient.fetchFilingDocument(filing.getSourceUrl());
                List<Document> chunks = narrativeChunker.chunkFilingHtml(html, filing);
                if (!chunks.isEmpty()) {
                    vectorStore.add(chunks);
                    embedded += chunks.size();
                }
                filingCount++;
            } catch (Exception ex) {
                log.warn("Failed to embed narrative for {}: {}", filing.getAccessionNumber(), ex.getMessage());
            }
        }
        return embedded;
    }

    private String buildAuditMessage(int metricsUpserted, int chunksEmbedded) {
        if (!hasValidApiKey()) {
            return String.format("Synced %d XBRL metrics into PostgreSQL. Vector embeddings skipped until LLM_API_KEY is configured.", metricsUpserted);
        }
        return String.format("Synced %d XBRL metrics and embedded %d filing narrative chunks into pgvector.", metricsUpserted, chunksEmbedded);
    }
}
