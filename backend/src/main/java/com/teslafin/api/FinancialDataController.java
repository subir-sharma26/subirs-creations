package com.teslafin.api;

import com.teslafin.finance.FinancialCalculationService;
import com.teslafin.finance.dto.FinancialStatementResponse;
import com.teslafin.finance.dto.YoYComparisonResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/financials")
@Tag(name = "Financial Statements", description = "Verified Tesla SEC financial tables and deterministic YoY comparisons")
public class FinancialDataController {

    private final FinancialCalculationService calculationService;

    public FinancialDataController(FinancialCalculationService calculationService) {
        this.calculationService = calculationService;
    }

    @GetMapping("/statements")
    @Operation(summary = "Fetch annual Tesla financial statements with YoY growth badges")
    public ResponseEntity<FinancialStatementResponse> getStatements(
            @RequestParam(required = false) Integer startYear,
            @RequestParam(required = false) Integer endYear
    ) {
        return ResponseEntity.ok(calculationService.getAnnualStatements(startYear, endYear));
    }

    @GetMapping("/compare")
    @Operation(summary = "Compare a Tesla financial metric year-over-year")
    public ResponseEntity<YoYComparisonResponse> compareYoY(
            @RequestParam(defaultValue = "REVENUE") String metric,
            @RequestParam(required = false) Integer year
    ) {
        return ResponseEntity.ok(calculationService.compareYoY(metric, year));
    }
}
