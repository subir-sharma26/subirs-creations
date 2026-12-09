package com.teslafin.api;

import com.teslafin.domain.IngestionAudit;
import com.teslafin.ingestion.FinancialIngestionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/ingest")
@Tag(name = "SEC Ingestion", description = "Sync Tesla SEC EDGAR XBRL financials and 10-K narratives")
public class IngestionController {

    private final FinancialIngestionService ingestionService;

    public IngestionController(FinancialIngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @PostMapping("/tesla")
    @Operation(summary = "Trigger live SEC EDGAR sync for Tesla (TSLA)")
    public ResponseEntity<IngestionAudit> syncTesla() {
        return ResponseEntity.ok(ingestionService.syncTeslaFromSec());
    }

    @GetMapping("/status")
    @Operation(summary = "Get latest ingestion audit and LLM readiness status")
    public ResponseEntity<Map<String, Object>> status() {
        return ResponseEntity.ok(Map.of(
                "llmConfigured", ingestionService.hasValidApiKey(),
                "latestAudit", ingestionService.getLatestAudit().orElse(null)
        ));
    }
}
