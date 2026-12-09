export interface YoYBadge {
  percentageChange: number;
  formattedText: string;
  direction: 'UP' | 'DOWN' | 'FLAT';
}

export interface StatementRow {
  metricCode: string;
  metricLabel: string;
  unit: string;
  calculationType: string;
  valuesByYear: Record<number, number>;
  yoyByYear: Record<number, YoYBadge>;
  citationsByYear: Record<number, string>;
}

export interface FinancialStatementResponse {
  ticker: string;
  companyName: string;
  fiscalPeriod: string;
  years: number[];
  rows: StatementRow[];
}

export interface YoYComparisonResponse {
  metricCode: string;
  metricLabel: string;
  unit: string;
  previousYear: number;
  previousValue: number;
  currentYear: number;
  currentValue: number;
  absoluteDelta: number;
  percentageChange: number | null;
  formattedChange: string;
  direction: 'UP' | 'DOWN' | 'FLAT';
  previousCitationUrl?: string;
  currentCitationUrl?: string;
}

export interface ForecastRequest {
  baseYear?: number;
  year1GrowthPct: number;
  year2GrowthPct?: number;
  ebitMarginDeltaBps?: number;
}

export interface ForecastRow {
  metricCode: string;
  metricLabel: string;
  unit: string;
  baseValue: number;
  year1Value: number;
  year2Value: number;
  year1Delta: number;
  year2Delta: number;
  year1GrowthPct: number;
  year2GrowthPct: number;
  baseMarginOfRevenuePct: number;
  year1MarginOfRevenuePct: number;
  year2MarginOfRevenuePct: number;
}

export interface ForecastResponse {
  baseYear: number;
  year1: number;
  year2: number;
  year1GrowthPct: number;
  year2GrowthPct: number;
  ebitMarginDeltaBps: number;
  assumptionsSummary: string;
  rows: ForecastRow[];
}

export interface TablePayload {
  title: string;
  columns: string[];
  rows: string[][];
}

export interface Citation {
  label: string;
  sourceUrl: string;
  fiscalYear?: number;
  sourceType: string;
}

export interface TraceStep {
  stepOrder: number;
  nodeId: string;
  nodeLabel: string;
  status: string;
  detail: string;
  durationMs: number;
}

export interface ChatResponse {
  answerMarkdown: string;
  llmUsed: boolean;
  tables: TablePayload[];
  citations: Citation[];
  pipelineTrace: TraceStep[];
}

export interface IngestionAudit {
  id: number;
  ticker: string;
  status: string;
  filingsProcessed: number;
  metricsUpserted: number;
  chunksEmbedded: number;
  message: string;
  startedAt: string;
  completedAt?: string;
}

export interface IngestionStatusResponse {
  llmConfigured: boolean;
  latestAudit: IngestionAudit | null;
}
