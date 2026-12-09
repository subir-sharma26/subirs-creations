import { Component, Input, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { TraceStep } from '../core/models/financial.models';

interface ArchitectureDetail {
  id: string;
  title: string;
  badge: string;
  summary: string;
  implementation: string;
}

@Component({
  selector: 'app-pipeline-diagram',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="card diagram-card">
      <div class="head">
        <div>
          <h3>Hybrid Agentic RAG &amp; MCP Server Architecture</h3>
          <p class="muted">
            Click any block in the HTML/SVG diagram below to understand the exact RAG strategy (Structured SQL + pgvector + Deterministic Math) and MCP Server (/sse) used in this app.
          </p>
        </div>
        <span class="pill pill-info">Interactive HTML Diagram</span>
      </div>

      <!-- Interactive SVG Architecture Diagram inside Angular HTML -->
      <div class="svg-wrap">
        <svg viewBox="0 0 1060 360" xmlns="http://www.w3.org/2000/svg">
          <defs>
            <marker id="arrB" markerWidth="9" markerHeight="9" refX="7" refY="3" orient="auto">
              <path d="M0,0 L0,6 L8,3 z" fill="#60a5fa" />
            </marker>
            <marker id="arrG" markerWidth="9" markerHeight="9" refX="7" refY="3" orient="auto">
              <path d="M0,0 L0,6 L8,3 z" fill="#4ade80" />
            </marker>
            <marker id="arrP" markerWidth="9" markerHeight="9" refX="7" refY="3" orient="auto">
              <path d="M0,0 L0,6 L8,3 z" fill="#c084fc" />
            </marker>
            <marker id="arrA" markerWidth="9" markerHeight="9" refX="7" refY="3" orient="auto">
              <path d="M0,0 L0,6 L8,3 z" fill="#fbbf24" />
            </marker>
          </defs>

          <!-- Inputs -->
          <g class="svg-node" (click)="selectBlock('angular')" [class.svg-selected]="selectedId() === 'angular'">
            <rect x="16" y="28" width="190" height="80" rx="12" fill="#182242" stroke="#3b82f6" stroke-width="2" />
            <text x="30" y="50" fill="#93c5fd" font-size="10" font-weight="700">1A. WEB CLIENT</text>
            <text x="30" y="70" fill="#e8eefc" font-size="13" font-weight="700">Angular UI / Chat</text>
            <text x="30" y="90" fill="#98a6cc" font-size="10.5">Tables, +10% Forecast, Chat</text>
          </g>

          <g class="svg-node" (click)="selectBlock('mcp_client')" [class.svg-selected]="selectedId() === 'mcp_client'">
            <rect x="16" y="138" width="190" height="80" rx="12" fill="#182242" stroke="#a855f7" stroke-width="2" />
            <text x="30" y="160" fill="#d8b4fe" font-size="10" font-weight="700">1B. EXTERNAL AGENTS</text>
            <text x="30" y="180" fill="#e8eefc" font-size="13" font-weight="700">MCP Clients</text>
            <text x="30" y="200" fill="#98a6cc" font-size="10.5">Antigravity / Claude / Cursor</text>
          </g>

          <g class="svg-node" (click)="selectBlock('sec_edgar')" [class.svg-selected]="selectedId() === 'sec_edgar'">
            <rect x="16" y="248" width="190" height="84" rx="12" fill="#182242" stroke="#f59e0b" stroke-width="2" />
            <text x="30" y="270" fill="#fcd34d" font-size="10" font-weight="700">DATA SOURCE</text>
            <text x="30" y="290" fill="#e8eefc" font-size="13" font-weight="700">SEC EDGAR API</text>
            <text x="30" y="310" fill="#98a6cc" font-size="10.5">XBRL Facts + 10-K/10-Q HTML</text>
          </g>

          <!-- Orchestration + MCP Server -->
          <g class="svg-node" (click)="selectBlock('spring_ai')" [class.svg-selected]="selectedId() === 'spring_ai'">
            <rect x="260" y="28" width="210" height="80" rx="12" fill="#182242" [attr.stroke]="hasNode('llm_synthesis') ? '#22c55e' : '#3b82f6'" stroke-width="2" />
            <text x="274" y="50" fill="#93c5fd" font-size="10" font-weight="700">2A. AGENTIC ROUTER</text>
            <text x="274" y="70" fill="#e8eefc" font-size="13" font-weight="700">Spring AI ChatClient</text>
            <text x="274" y="90" fill="#98a6cc" font-size="10.5">Routes intent to Java &#64;Tools</text>
          </g>

          <g class="svg-node" (click)="selectBlock('mcp_server')" [class.svg-selected]="selectedId() === 'mcp_server'">
            <rect x="260" y="138" width="210" height="80" rx="12" fill="#182242" stroke="#a855f7" stroke-width="2" />
            <text x="274" y="160" fill="#d8b4fe" font-size="10" font-weight="700">2B. MCP SERVER (HTTP/SSE)</text>
            <text x="274" y="180" fill="#e8eefc" font-size="13" font-weight="700">Spring AI MCP (/sse)</text>
            <text x="274" y="200" fill="#98a6cc" font-size="10.5">MethodToolCallbackProvider</text>
          </g>

          <g class="svg-node" (click)="selectBlock('ingestion')" [class.svg-selected]="selectedId() === 'ingestion'">
            <rect x="260" y="248" width="210" height="84" rx="12" fill="#182242" stroke="#f59e0b" stroke-width="2" />
            <text x="274" y="270" fill="#fcd34d" font-size="10" font-weight="700">ETL &amp; CHUNKING</text>
            <text x="274" y="290" fill="#e8eefc" font-size="13" font-weight="700">Ingestion Service</text>
            <text x="274" y="310" fill="#98a6cc" font-size="10.5">XBRL Parser + 1800c Chunker</text>
          </g>

          <!-- Shared Tools -->
          <g class="svg-node" (click)="selectBlock('tools')" [class.svg-selected]="selectedId() === 'tools'">
            <rect x="525" y="70" width="225" height="120" rx="12" fill="#182242" [attr.stroke]="hasNode('yoy_math_engine') || hasNode('forecast_engine') || hasNode('postgres_statements') ? '#22c55e' : '#3b82f6'" stroke-width="2.2" />
            <text x="540" y="94" fill="#4ade80" font-size="10" font-weight="700">3. SHARED &#64;TOOL LAYER</text>
            <text x="540" y="114" fill="#e8eefc" font-size="13.5" font-weight="700">FinancialAiTools</text>
            <text x="540" y="135" fill="#cbd5e1" font-size="10.5">• compareMetricYearOverYear</text>
            <text x="540" y="151" fill="#cbd5e1" font-size="10.5">• simulateGrowthForecast (+10%)</text>
            <text x="540" y="167" fill="#cbd5e1" font-size="10.5">• getAnnualFinancialMetrics</text>
            <text x="540" y="183" fill="#cbd5e1" font-size="10.5">• searchSecFilingNarratives</text>
          </g>

          <!-- Hybrid Storage (Structured SQL vs Vector RAG) -->
          <g class="svg-node" (click)="selectBlock('postgres_math')" [class.svg-selected]="selectedId() === 'postgres_math'">
            <rect x="810" y="28" width="232" height="135" rx="12" fill="#182242" [attr.stroke]="hasNode('yoy_math_engine') || hasNode('forecast_engine') ? '#22c55e' : '#3b82f6'" stroke-width="2" />
            <text x="824" y="52" fill="#4ade80" font-size="10" font-weight="700">4A. STRUCTURED RAG + MATH</text>
            <text x="824" y="72" fill="#e8eefc" font-size="13" font-weight="700">PostgreSQL + BigDecimal</text>
            <text x="824" y="94" fill="#98a6cc" font-size="10.5">• financial_metrics (exact XBRL)</text>
            <text x="824" y="110" fill="#98a6cc" font-size="10.5">• YoY % (+5.00% / -4.00%)</text>
            <text x="824" y="126" fill="#98a6cc" font-size="10.5">• EBIT &amp; EBITDA Forecasts</text>
            <text x="824" y="146" fill="#4ade80" font-size="10" font-weight="700">Zero LLM Arithmetic</text>
          </g>

          <g class="svg-node" (click)="selectBlock('pgvector')" [class.svg-selected]="selectedId() === 'pgvector'">
            <rect x="810" y="195" width="232" height="137" rx="12" fill="#182242" [attr.stroke]="hasNode('pgvector_rag') ? '#22c55e' : '#f59e0b'" stroke-width="2" />
            <text x="824" y="219" fill="#fcd34d" font-size="10" font-weight="700">4B. VECTOR RAG (SEMANTIC)</text>
            <text x="824" y="239" fill="#e8eefc" font-size="13" font-weight="700">pgvector (HNSW Index)</text>
            <text x="824" y="261" fill="#98a6cc" font-size="10.5">• 1536-dim OpenAI Embeddings</text>
            <text x="824" y="277" fill="#98a6cc" font-size="10.5">• Cosine similarity search</text>
            <text x="824" y="293" fill="#98a6cc" font-size="10.5">• 10-K/10-Q MD&amp;A + Risk text</text>
            <text x="824" y="313" fill="#fcd34d" font-size="10" font-weight="700">Grounded SEC Citations</text>
          </g>

          <!-- Connectors -->
          <line x1="206" y1="68" x2="252" y2="68" stroke="#60a5fa" stroke-width="2" marker-end="url(#arrB)" />
          <line x1="206" y1="178" x2="252" y2="178" stroke="#c084fc" stroke-width="2" marker-end="url(#arrP)" />
          <line x1="206" y1="290" x2="252" y2="290" stroke="#fbbf24" stroke-width="2" marker-end="url(#arrA)" />
          <line x1="470" y1="78" x2="517" y2="108" stroke="#60a5fa" stroke-width="2" marker-end="url(#arrB)" />
          <line x1="470" y1="178" x2="517" y2="148" stroke="#c084fc" stroke-width="2" marker-end="url(#arrP)" />
          <line x1="750" y1="112" x2="802" y2="92" stroke="#4ade80" stroke-width="2" marker-end="url(#arrG)" />
          <line x1="750" y1="158" x2="802" y2="235" stroke="#fbbf24" stroke-width="2" marker-end="url(#arrA)" />
          <line x1="470" y1="274" x2="802" y2="135" stroke="#fbbf24" stroke-width="1.6" stroke-dasharray="4,3" marker-end="url(#arrA)" />
          <line x1="470" y1="300" x2="802" y2="290" stroke="#fbbf24" stroke-width="1.6" stroke-dasharray="4,3" marker-end="url(#arrA)" />
        </svg>
      </div>

      <!-- Selected Node Deep-Dive Panel -->
      @if (selectedDetail(); as d) {
        <div class="inspector-panel">
          <div class="inspector-top">
            <strong>{{ d.title }}</strong>
            <span class="pill pill-info">{{ d.badge }}</span>
          </div>
          <p>{{ d.summary }}</p>
          <div class="code-ref">{{ d.implementation }}</div>
        </div>
      }

      <!-- Hybrid RAG & MCP Summary Cards -->
      <div class="explain-grid">
        <div class="explain-card">
          <h4>What Kind of RAG Is Used? <span class="pill pill-up">Hybrid Agentic RAG</span></h4>
          <p>
            Instead of naive vector-only RAG (which breaks financial tables and causes LLM math errors), this app combines:
            <strong>(1) Structured SQL RAG</strong> on PostgreSQL XBRL tables + deterministic <code>BigDecimal</code> math for YoY % and EBIT/EBITDA forecasts, and
            <strong>(2) Semantic Vector RAG</strong> on <code>pgvector</code> (HNSW cosine similarity) for 10-K/10-Q narrative explanations &amp; citations.
          </p>
        </div>
        <div class="explain-card">
          <h4>What Kind of MCP Is Used? <span class="pill pill-info">Spring AI WebMVC MCP Server</span></h4>
          <p>
            <code>McpServerConfig</code> uses <code>spring-ai-starter-mcp-server-webmvc</code> and <code>MethodToolCallbackProvider</code> to expose all 4 <code>&#64;Tool</code> methods over <strong>HTTP / Server-Sent Events (<code>/sse</code> &amp; <code>/mcp/</code>)</strong>.
            External AI agents (Antigravity, Claude Desktop, Cursor) can call the exact same verified Tesla tools in production Docker deployments.
          </p>
        </div>
      </div>

      <!-- Live Execution Trace -->
      <div class="trace-section">
        <h4>Latest Query Execution Trace</h4>
        @if (trace.length === 0) {
          <p class="muted">Ask a question in the <strong>Financial AI Chat</strong> tab to see live step-by-step node activations, timings, and tool calls here.</p>
        } @else {
          <div class="trace-list">
            @for (step of trace; track step.stepOrder) {
              <div class="trace-item">
                <div class="trace-num">{{ step.stepOrder }}</div>
                <div class="trace-main">
                  <div class="trace-top">
                    <strong>{{ step.nodeLabel }}</strong>
                    <span class="pill" [ngClass]="step.status === 'SUCCESS' ? 'pill-up' : step.status === 'SKIPPED' ? 'pill-warn' : 'pill-down'">
                      {{ step.status }}
                    </span>
                    <span class="muted">{{ step.durationMs }} ms</span>
                  </div>
                  <div class="trace-detail">{{ step.detail }}</div>
                </div>
              </div>
            }
          </div>
        }
      </div>
    </div>
  `,
  styles: [`
    .diagram-card { display: flex; flex-direction: column; gap: 18px; }
    .head { display: flex; justify-content: space-between; align-items: flex-start; gap: 12px; }
    .head h3 { margin: 0 0 4px; }
    .muted { color: var(--muted); font-size: 12px; margin: 0; }
    .svg-wrap { background: var(--bg); border: 1px solid var(--border); border-radius: 12px; padding: 14px; overflow-x: auto; }
    svg { width: 100%; min-width: 820px; height: auto; display: block; }
    .svg-node { cursor: pointer; transition: opacity 0.15s; }
    .svg-node:hover { opacity: 0.88; }
    .svg-selected rect { stroke-width: 3; filter: drop-shadow(0 0 6px rgba(96, 165, 250, 0.45)); }
    .inspector-panel { background: var(--surface-elevated); border: 1px solid var(--accent); border-radius: 12px; padding: 14px 16px; }
    .inspector-top { display: flex; justify-content: space-between; align-items: center; gap: 10px; margin-bottom: 6px; }
    .inspector-panel p { margin: 0 0 8px; font-size: 13px; color: var(--text); }
    .code-ref { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 11.5px; color: #93c5fd; }
    .explain-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; }
    @media (max-width: 900px) { .explain-grid { grid-template-columns: 1fr; } }
    .explain-card { background: var(--bg); border: 1px solid var(--border); border-radius: 12px; padding: 14px 16px; }
    .explain-card h4 { margin: 0 0 8px; font-size: 14px; display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
    .explain-card p { margin: 0; font-size: 12.5px; color: var(--muted); }
    .explain-card code { background: rgba(148,163,184,0.16); padding: 1px 5px; border-radius: 4px; color: #e2e8f0; }
    .trace-section h4 { margin: 0 0 10px; font-size: 14px; }
    .trace-list { display: flex; flex-direction: column; gap: 8px; }
    .trace-item { display: flex; gap: 12px; align-items: flex-start; background: var(--bg); border: 1px solid var(--border); border-radius: 10px; padding: 10px 12px; }
    .trace-num { width: 24px; height: 24px; border-radius: 999px; background: var(--accent-soft); color: #93c5fd; display: grid; place-items: center; font-size: 12px; font-weight: 700; flex-shrink: 0; }
    .trace-main { flex: 1; }
    .trace-top { display: flex; align-items: center; gap: 8px; font-size: 13px; }
    .trace-detail { font-size: 12px; color: var(--muted); margin-top: 3px; }
  `]
})
export class PipelineDiagramComponent {
  @Input() trace: TraceStep[] = [];

  selectedId = signal<string>('tools');

  private readonly details: Record<string, ArchitectureDetail> = {
    angular: {
      id: 'angular',
      title: 'Angular 19 Frontend + Nginx Proxy',
      badge: 'UI Layer',
      summary: 'Displays multi-year SEC tables, YoY +/- pills, ECharts charts, the +10% EBIT/EBITDA What-If Simulator, and Grounded Chat.',
      implementation: 'frontend/src/app/features/* + frontend/nginx.conf (/api/ & /sse proxied)'
    },
    mcp_client: {
      id: 'mcp_client',
      title: 'External MCP Clients (Antigravity / Claude / Cursor)',
      badge: 'MCP Consumer',
      summary: 'Connects over HTTP/SSE to discover and invoke Tesla SEC tools directly from external AI assistants.',
      implementation: 'Client config: { "mcpServers": { "tesla-fin-ai": { "url": "http://localhost:8080/sse" } } }'
    },
    sec_edgar: {
      id: 'sec_edgar',
      title: 'SEC EDGAR Official API (CIK 0001318605)',
      badge: 'Authoritative Data',
      summary: 'Provides official Tesla 10-K/10-Q XBRL facts JSON and full filing HTML documents with SEC User-Agent & rate limiting.',
      implementation: 'backend/src/main/java/com/teslafin/sec/SecEdgarClient.java'
    },
    spring_ai: {
      id: 'spring_ai',
      title: 'Spring AI ChatClient (Agentic RAG Router)',
      badge: 'In-App AI',
      summary: 'Never performs raw arithmetic in LLM text. Routes questions to @Tool functions and synthesizes grounded explanations + citations.',
      implementation: 'backend/src/main/java/com/teslafin/ai/FinancialChatService.java'
    },
    mcp_server: {
      id: 'mcp_server',
      title: 'Spring AI WebMVC MCP Server (/sse)',
      badge: 'MCP Server',
      summary: 'Exposes FinancialAiTools over HTTP Server-Sent Events (SYNC mode) via MethodToolCallbackProvider for production/Docker use.',
      implementation: 'backend/src/main/java/com/teslafin/config/McpServerConfig.java'
    },
    ingestion: {
      id: 'ingestion',
      title: 'SEC XBRL & Narrative Chunking Pipeline',
      badge: 'ETL + Embeddings',
      summary: 'Maps 350-375 day 10-K XBRL facts into PostgreSQL, derives EBITDA = EBIT + D&A, and embeds 1,800-char overlapping chunks into pgvector.',
      implementation: 'FinancialIngestionService.java + SecXbrlParser.java + NarrativeChunker.java'
    },
    tools: {
      id: 'tools',
      title: 'Shared @Tool Registry (FinancialAiTools)',
      badge: 'Zero-Hallucination Core',
      summary: 'Shared by both the in-app ChatClient and the MCP Server so every consumer gets identical BigDecimal math and pgvector citations.',
      implementation: 'backend/src/main/java/com/teslafin/ai/FinancialAiTools.java'
    },
    postgres_math: {
      id: 'postgres_math',
      title: 'Structured SQL Store + Deterministic BigDecimal Engine',
      badge: 'Quantitative RAG',
      summary: 'Stores canonical SEC metrics in PostgreSQL and calculates exact YoY % (+5.00% / -4.00%) and EBIT/EBITDA +10% projections.',
      implementation: 'FinancialCalculationService.java + V1__init_financial_schema.sql'
    },
    pgvector: {
      id: 'pgvector',
      title: 'pgvector HNSW Semantic Vector Store',
      badge: 'Qualitative RAG',
      summary: 'Stores 1536-dim OpenAI embeddings of Tesla 10-K/10-Q narratives with fiscal_year metadata filters and direct SEC URLs.',
      implementation: 'spring-ai-starter-vector-store-pgvector (HNSW, COSINE_DISTANCE)'
    }
  };

  selectBlock(id: string): void {
    this.selectedId.set(id);
  }

  selectedDetail(): ArchitectureDetail | undefined {
    return this.details[this.selectedId()];
  }

  hasNode(nodeId: string): boolean {
    return this.trace.some((t) => t.nodeId === nodeId && t.status === 'SUCCESS');
  }
}
