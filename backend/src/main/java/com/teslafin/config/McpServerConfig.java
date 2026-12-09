package com.teslafin.config;

import com.teslafin.ai.FinancialAiTools;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Exposes Tesla's deterministic financial calculation and SEC RAG tools
 * as a Model Context Protocol (MCP) Server over Spring WebMVC SSE.
 */
@Configuration
public class McpServerConfig {

    @Bean
    public ToolCallbackProvider teslaFinancialMcpTools(FinancialAiTools financialAiTools) {
        return MethodToolCallbackProvider.builder()
                .toolObjects(financialAiTools)
                .build();
    }
}
