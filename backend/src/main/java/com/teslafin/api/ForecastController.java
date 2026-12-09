package com.teslafin.api;

import com.teslafin.finance.FinancialCalculationService;
import com.teslafin.finance.dto.ForecastRequest;
import com.teslafin.finance.dto.ForecastResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/forecast")
@Tag(name = "What-If Simulator", description = "Deterministic multi-year EBIT & EBITDA projection engine")
public class ForecastController {

    private final FinancialCalculationService calculationService;

    public ForecastController(FinancialCalculationService calculationService) {
        this.calculationService = calculationService;
    }

    @PostMapping("/simulate")
    @Operation(summary = "Project Revenue, Gross Profit, EBIT, D&A, EBITDA, and Net Income under growth assumptions")
    public ResponseEntity<ForecastResponse> simulate(@Valid @RequestBody ForecastRequest request) {
        return ResponseEntity.ok(calculationService.projectScenario(request));
    }
}
