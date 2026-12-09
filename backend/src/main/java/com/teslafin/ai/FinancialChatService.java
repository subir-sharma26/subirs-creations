package com.teslafin.ai;

import com.teslafin.finance.dto.ChatDtos.ChatResponse;
import com.teslafin.finance.dto.ChatDtos.TraceStep;
import com.teslafin.finance.dto.ForecastResponse;
import com.teslafin.finance.dto.YoYComparisonResponse;
import com.teslafin.ingestion.FinancialIngestionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class FinancialChatService {

    private static final Logger log = LoggerFactory.getLogger(FinancialChatService.class);
    private static final Pattern PCT_PATTERN = Pattern.compile("(-?\\d+(?:\\.\\d+)?)\\s*%");
    private static final Pattern YEAR_PATTERN = Pattern.compile("\\b(20\\d{2})\\b");

    private static final String SYSTEM_PROMPT = """
            You are Tesla Financial AI, a strict zero-hallucination financial analyst assistant for Tesla, Inc. (TSLA).
            RULES YOU MUST OBEY:
            1. NEVER invent, guess, or mentally calculate financial numbers, growth percentages, EBIT, or EBITDA.
            2. ALWAYS call the provided Java tools (`compareMetricYearOverYear`, `getAnnualFinancialMetrics`, `simulateGrowthForecast`, `searchSecFilingNarratives`) to obtain verified numbers and SEC citations.
            3. When comparing against a previous year, always state BOTH years' exact values and the exact signed percentage change (e.g. "+5.00% growth" or "-4.00% decline") returned by the tool.
            4. When asked about future growth scenarios (e.g. 10% next year or next-next year), call `simulateGrowthForecast` and clearly explain the projected Revenue, EBIT, and EBITDA figures.
            5. If data is missing or unavailable, explicitly state that it is not present in the synced SEC database.
            6. Keep answers clear, structured, and reference the SEC filing citations.
            """;

    private final ChatClient chatClient;
    private final FinancialAiTools tools;
    private final FinancialIngestionService ingestionService;

    public FinancialChatService(
            ChatClient.Builder chatClientBuilder,
            FinancialAiTools tools,
            FinancialIngestionService ingestionService
    ) {
        this.tools = tools;
        this.ingestionService = ingestionService;
        this.chatClient = chatClientBuilder
                .defaultSystem(SYSTEM_PROMPT)
                .defaultTools(tools)
                .build();
    }

    public ChatResponse chat(String userMessage) {
        ChatExecutionContext.start();
        long startAll = System.currentTimeMillis();
        try {
            ChatExecutionContext.addStep(
                    "user_query",
                    "User Query Received",
                    "SUCCESS",
                    userMessage,
                    0
            );

            if (!ingestionService.hasValidApiKey()) {
                return runDeterministicFallback(userMessage,
                        "LLM_API_KEY is not configured yet, so I routed your question directly through the **Deterministic SEC Financial Engine**.");
            }

            try {
                long llmStart = System.currentTimeMillis();
                String answer = chatClient.prompt()
                        .user(userMessage)
                        .call()
                        .content();

                ChatExecutionContext.addStep(
                        "llm_synthesis",
                        "Spring AI Grounded Synthesis",
                        "SUCCESS",
                        "Composed grounded response from tool outputs & pgvector context",
                        System.currentTimeMillis() - llmStart
                );

                var bag = ChatExecutionContext.current();
                return new ChatResponse(
                        answer,
                        true,
                        bag.tables(),
                        bag.citations(),
                        bag.steps()
                );
            } catch (Exception ex) {
                log.warn("LLM call failed ({}), falling back to deterministic engine", ex.getMessage());
                return runDeterministicFallback(userMessage,
                        "Cloud LLM call failed (`" + ex.getMessage() + "`), so I answered using the **Deterministic SEC Financial Engine**.");
            }
        } finally {
            ChatExecutionContext.clear();
        }
    }

    private ChatResponse runDeterministicFallback(String message, String noticeBanner) {
        String lower = message.toLowerCase(Locale.ROOT);
        StringBuilder md = new StringBuilder();
        md.append("> **Deterministic Mode:** ").append(noticeBanner).append("\n\n");

        Integer year = extractYear(lower);
        Matcher pctMatcher = PCT_PATTERN.matcher(lower);

        try {
            if (pctMatcher.find() || lower.contains("next year") || lower.contains("forecast") || lower.contains("project")) {
                double g = pctMatcher.reset().find() ? Double.parseDouble(pctMatcher.group(1)) : 10.0;
                ForecastResponse forecast = tools.simulateGrowthForecast(g, g, 0);
                md.append("### What-If Growth Simulation (").append(String.format("%+.2f%%", g)).append(")\n")
                        .append(forecast.assumptionsSummary()).append("\n\n")
                        .append("See the generated projection table below for **Revenue, Gross Profit, EBIT, D&A, EBITDA, and Net Income**.");
            } else if (lower.contains("growth") || lower.contains("compare") || lower.contains("previous") || lower.contains("yoy")) {
                String metric = inferMetricCode(lower);
                YoYComparisonResponse cmp = tools.compareMetricYearOverYear(metric, year);
                md.append(String.format(
                        "### %s Year-over-Year Comparison (FY%d vs FY%d)\n- **FY%d:** `%s`\n- **FY%d:** `%s`\n- **Change:** **%s**",
                        cmp.metricLabel(), cmp.previousYear(), cmp.currentYear(),
                        cmp.previousYear(), cmp.previousValue().toPlainString(),
                        cmp.currentYear(), cmp.currentValue().toPlainString(),
                        cmp.formattedChange()
                ));
            } else {
                var stmt = tools.getAnnualFinancialMetrics(null, null);
                md.append("### Tesla Historical SEC Financial Summary\nLoaded **")
                        .append(stmt.rows().size())
                        .append("** verified SEC metrics across fiscal years ")
                        .append(stmt.years())
                        .append(".");
            }
        } catch (Exception ex) {
            ChatExecutionContext.addStep("fallback_error", "Deterministic Engine", "FAILED", ex.getMessage(), 0);
            md.append("Unable to compute result: ").append(ex.getMessage())
                    .append(". Try clicking **Sync SEC EDGAR Data** first.");
        }

        var bag = ChatExecutionContext.current();
        List<TraceStep> steps = new ArrayList<>(bag.steps());
        steps.add(new TraceStep(steps.size() + 1, "response_render", "Verified UI Output", "SUCCESS", "Delivered tables & citations without LLM arithmetic", 1));
        return new ChatResponse(md.toString(), false, bag.tables(), bag.citations(), steps);
    }

    private Integer extractYear(String text) {
        Matcher m = YEAR_PATTERN.matcher(text);
        Integer found = null;
        while (m.find()) {
            found = Integer.parseInt(m.group(1));
        }
        return found;
    }

    private String inferMetricCode(String text) {
        if (text.contains("ebitda")) return "EBITDA";
        if (text.contains("ebit") || text.contains("operating income")) return "EBIT";
        if (text.contains("net income") || text.contains("profit")) return "NET_INCOME";
        if (text.contains("gross")) return "GROSS_PROFIT";
        if (text.contains("cash flow") || text.contains("fcf")) return "FREE_CASH_FLOW";
        return "REVENUE";
    }
}
