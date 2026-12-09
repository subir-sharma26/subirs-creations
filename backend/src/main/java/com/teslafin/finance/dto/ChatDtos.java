package com.teslafin.finance.dto;

import jakarta.validation.constraints.NotBlank;
import java.util.List;

public final class ChatDtos {

    private ChatDtos() {
    }

    public record ChatRequest(
            @NotBlank(message = "Message cannot be blank")
            String message
    ) {
    }

    public record TablePayload(
            String title,
            List<String> columns,
            List<List<String>> rows
    ) {
    }

    public record Citation(
            String label,
            String sourceUrl,
            Integer fiscalYear,
            String sourceType
    ) {
    }

    public record TraceStep(
            int stepOrder,
            String nodeId,
            String nodeLabel,
            String status,
            String detail,
            long durationMs
    ) {
    }

    public record ChatResponse(
            String answerMarkdown,
            boolean llmUsed,
            List<TablePayload> tables,
            List<Citation> citations,
            List<TraceStep> pipelineTrace
    ) {
    }
}
