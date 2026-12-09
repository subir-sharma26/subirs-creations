package com.teslafin.ai;

import com.teslafin.finance.dto.ChatDtos.Citation;
import com.teslafin.finance.dto.ChatDtos.TablePayload;
import com.teslafin.finance.dto.ChatDtos.TraceStep;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Thread-scoped collector capturing deterministic tables, SEC citations, and pipeline trace steps
 * produced by Spring AI tool calls during a single chat turn.
 */
public final class ChatExecutionContext {

    private static final ThreadLocal<ExecutionBag> HOLDER = new ThreadLocal<>();

    private ChatExecutionContext() {
    }

    public static void start() {
        HOLDER.set(new ExecutionBag());
    }

    public static ExecutionBag current() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }

    public static void addStep(String nodeId, String nodeLabel, String status, String detail, long durationMs) {
        ExecutionBag bag = HOLDER.get();
        if (bag != null) {
            bag.steps.add(new TraceStep(bag.steps.size() + 1, nodeId, nodeLabel, status, detail, durationMs));
        }
    }

    public static void addTable(TablePayload table) {
        ExecutionBag bag = HOLDER.get();
        if (bag != null && table != null) {
            bag.tables.add(table);
        }
    }

    public static void addCitation(Citation citation) {
        ExecutionBag bag = HOLDER.get();
        if (bag != null && citation != null && citation.sourceUrl() != null) {
            bag.citationsByUrl.putIfAbsent(citation.sourceUrl() + ":" + citation.fiscalYear(), citation);
        }
    }

    public static final class ExecutionBag {
        private final List<TraceStep> steps = new ArrayList<>();
        private final List<TablePayload> tables = new ArrayList<>();
        private final Map<String, Citation> citationsByUrl = new LinkedHashMap<>();

        public List<TraceStep> steps() {
            return List.copyOf(steps);
        }

        public List<TablePayload> tables() {
            return List.copyOf(tables);
        }

        public List<Citation> citations() {
            return List.copyOf(citationsByUrl.values());
        }
    }
}
