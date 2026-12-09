import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FinancialApiService } from './core/services/financial-api.service';
import {
  FinancialStatementResponse,
  IngestionStatusResponse,
  TraceStep
} from './core/models/financial.models';
import { FinancialTableComponent } from './features/financial-table.component';
import { ForecastSimulatorComponent } from './features/forecast-simulator.component';
import { FinancialChatComponent } from './features/financial-chat.component';
import { PipelineDiagramComponent } from './features/pipeline-diagram.component';

type ActiveTab = 'statements' | 'simulator' | 'chat' | 'diagram';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [
    CommonModule,
    FinancialTableComponent,
    ForecastSimulatorComponent,
    FinancialChatComponent,
    PipelineDiagramComponent
  ],
  template: `
    <div class="shell">
      <header class="topbar card">
        <div class="brand">
          <div class="logo">TSLA</div>
          <div>
            <h1>Tesla Financial AI</h1>
            <p class="subtitle">SEC EDGAR Hybrid RAG · PostgreSQL + pgvector · Deterministic EBIT/EBITDA Engine</p>
          </div>
        </div>

        <div class="header-actions">
          @if (status(); as st) {
            <span class="pill" [ngClass]="st.llmConfigured ? 'pill-up' : 'pill-warn'">
              {{ st.llmConfigured ? 'Cloud LLM + RAG Active' : 'Deterministic Mode (No LLM Key)' }}
            </span>
            @if (st.latestAudit) {
              <span class="pill pill-info">
                Last Sync: {{ st.latestAudit.status }} ({{ st.latestAudit.metricsUpserted }} metrics)
              </span>
            }
          }
          <button class="btn btn-primary" (click)="syncSecData()" [disabled]="syncing()">
            {{ syncing() ? 'Syncing SEC EDGAR...' : 'Sync SEC EDGAR Data' }}
          </button>
        </div>
      </header>

      @if (syncBanner()) {
        <div class="card sync-banner">{{ syncBanner() }}</div>
      }

      <nav class="tabs">
        <button class="tab" [class.active]="activeTab() === 'statements'" (click)="activeTab.set('statements')">
          Statements &amp; YoY Growth
        </button>
        <button class="tab" [class.active]="activeTab() === 'simulator'" (click)="activeTab.set('simulator')">
          What-If Growth Simulator (EBIT / EBITDA)
        </button>
        <button class="tab" [class.active]="activeTab() === 'chat'" (click)="activeTab.set('chat')">
          Financial AI Chat
        </button>
        <button class="tab" [class.active]="activeTab() === 'diagram'" (click)="activeTab.set('diagram')">
          AI Architecture &amp; Pipeline Diagram
        </button>
      </nav>

      <main class="main-content">
        @switch (activeTab()) {
          @case ('statements') {
            <app-financial-table [statements]="statements()" />
          }
          @case ('simulator') {
            <app-forecast-simulator [statements]="statements()" />
          }
          @case ('chat') {
            <app-financial-chat
              (traceUpdated)="latestTrace.set($event)"
              (inspectTrace)="onInspectTrace($event)"
            />
          }
          @case ('diagram') {
            <app-pipeline-diagram [trace]="latestTrace()" />
          }
        }
      </main>
    </div>
  `,
  styles: [`
    .shell { max-width: 1320px; margin: 0 auto; padding: 20px; display: flex; flex-direction: column; gap: 16px; }
    .topbar { display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 16px; }
    .brand { display: flex; align-items: center; gap: 14px; }
    .logo {
      width: 44px; height: 44px; border-radius: 12px;
      background: linear-gradient(135deg, #ef4444, #3b82f6);
      display: grid; place-items: center; font-weight: 800; font-size: 13px; letter-spacing: 0.04em;
    }
    h1 { margin: 0; font-size: 20px; }
    .subtitle { margin: 2px 0 0; font-size: 12px; color: var(--muted); }
    .header-actions { display: flex; flex-wrap: wrap; align-items: center; gap: 10px; }
    .sync-banner { border-color: var(--accent); background: rgba(59, 130, 246, 0.1); font-size: 13px; }
    .tabs { display: flex; flex-wrap: wrap; gap: 8px; }
    .tab {
      background: var(--surface);
      color: var(--muted);
      border: 1px solid var(--border);
      border-radius: 10px;
      padding: 9px 15px;
      font-size: 13px;
      font-weight: 600;
      cursor: pointer;
    }
    .tab.active {
      background: var(--accent-soft);
      color: #fff;
      border-color: var(--accent);
    }
  `]
})
export class AppComponent implements OnInit {
  private readonly api = inject(FinancialApiService);

  activeTab = signal<ActiveTab>('statements');
  statements = signal<FinancialStatementResponse | null>(null);
  status = signal<IngestionStatusResponse | null>(null);
  syncing = signal(false);
  syncBanner = signal<string | null>(null);
  latestTrace = signal<TraceStep[]>([]);

  ngOnInit(): void {
    this.loadData();
  }

  loadData(): void {
    this.api.getIngestionStatus().subscribe({
      next: (s) => this.status.set(s),
      error: () => {}
    });
    this.api.getStatements().subscribe({
      next: (res) => this.statements.set(res),
      error: () => {}
    });
  }

  syncSecData(): void {
    this.syncing.set(true);
    this.syncBanner.set('Fetching official Tesla 10-K/10-Q filings and XBRL metrics from SEC EDGAR...');
    this.api.syncTesla().subscribe({
      next: (audit) => {
        this.syncing.set(false);
        this.syncBanner.set(audit.message);
        this.loadData();
      },
      error: (err) => {
        this.syncing.set(false);
        this.syncBanner.set(err?.error?.detail ?? 'SEC EDGAR sync failed. Check network and SEC_USER_AGENT.');
      }
    });
  }

  onInspectTrace(trace: TraceStep[]): void {
    this.latestTrace.set(trace);
    this.activeTab.set('diagram');
  }
}
