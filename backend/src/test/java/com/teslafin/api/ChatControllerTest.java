package com.teslafin.api;

import com.teslafin.ai.FinancialAiTools;
import com.teslafin.ai.FinancialChatService;
import com.teslafin.finance.dto.ChatDtos.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ChatController.class)
class ChatControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FinancialChatService chatService;

    @MockitoBean
    private FinancialAiTools financialAiTools;

    @Test
    void postChat_returnsGroundedEnvelope() throws Exception {
        ChatResponse mockRes = new ChatResponse(
                "Revenue grew +5.00% growth vs prior year.",
                true,
                List.of(new TablePayload("YoY", List.of("Year", "Revenue"), List.of(List.of("FY2024", "$97.69B")))),
                List.of(new Citation("Tesla 10-K FY2024", "https://www.sec.gov/test", 2024, "SEC_XBRL")),
                List.of(new TraceStep(1, "yoy_math_engine", "Deterministic YoY Engine", "SUCCESS", "Computed +5.00%", 4))
        );
        when(chatService.chat("What was revenue growth?")).thenReturn(mockRes);

        mockMvc.perform(post("/api/v1/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"What was revenue growth?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.llmUsed").value(true))
                .andExpect(jsonPath("$.tables[0].title").value("YoY"))
                .andExpect(jsonPath("$.pipelineTrace[0].nodeId").value("yoy_math_engine"));
    }

    @Test
    void postChat_rejectsBlankMessage() throws Exception {
        mockMvc.perform(post("/api/v1/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"   \"}"))
                .andExpect(status().isBadRequest());
    }
}
