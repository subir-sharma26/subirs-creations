package com.teslafin.api;

import com.teslafin.ai.FinancialChatService;
import com.teslafin.finance.dto.ChatDtos.ChatRequest;
import com.teslafin.finance.dto.ChatDtos.ChatResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/chat")
@Tag(name = "Financial AI Chat", description = "Grounded Hybrid RAG + Tool-Calling Financial Chat")
public class ChatController {

    private final FinancialChatService chatService;

    public ChatController(FinancialChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping
    @Operation(summary = "Ask a financial question about Tesla and receive grounded tables, citations, and AI trace")
    public ResponseEntity<ChatResponse> ask(@Valid @RequestBody ChatRequest request) {
        return ResponseEntity.ok(chatService.chat(request.message()));
    }
}
