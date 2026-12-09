import { Component, EventEmitter, Output, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { FinancialApiService } from '../core/services/financial-api.service';
import { ChatResponse, TraceStep } from '../core/models/financial.models';

interface ChatTurn {
  role: 'user' | 'assistant';
  text: string;
  response?: ChatResponse;
}

@Component({
  selector: 'app-financial-chat',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="card chat-container">
      <div class="chat-header">
        <div>
          <h3>Tesla Grounded Financial AI Chat</h3>
          <p class="muted">Zero-hallucination Hybrid RAG: numbers come from PostgreSQL + Java tools; commentary comes from SEC 10-K/10-Q pgvector search.</p>
        </div>
      </div>

      <div class="starter-chips">
        @for (prompt of starterPrompts; track prompt) {
          <button class="chip" (click)="sendPrompt(prompt)" [disabled]="sending()">{{ prompt }}</button>
        }
      </div>

      <div class="messages">
        @if (turns().length === 0) {
          <div class="empty-chat">
            Ask a question above or click a starter prompt to query Tesla's SEC financials and view the live AI trace diagram.
          </div>
        }

        @for (turn of turns(); track $index) {
          <div class="turn" [class.user-turn]="turn.role === 'user'" [class.assistant-turn]="turn.role === 'assistant'">
            <div class="turn-meta">
              <strong>{{ turn.role === 'user' ? 'You' : 'Tesla Financial AI' }}</strong>
              @if (turn.response) {
                <span class="pill" [ngClass]="turn.response.llmUsed ? 'pill-up' : 'pill-warn'">
                  {{ turn.response.llmUsed ? 'Spring AI + Deterministic Tools' : 'Deterministic Engine Mode' }}
                </span>
                @if (turn.response.pipelineTrace.length > 0) {
                  <button class="link-btn" (click)="inspectTrace.emit(turn.response.pipelineTrace)">
                    Inspect AI Pipeline Diagram ({{ turn.response.pipelineTrace.length }} steps) →
                  </button>
                }
              }
            </div>

            <div class="turn-body">{{ turn.text }}</div>

            @if (turn.response?.tables?.length) {
              @for (tbl of turn.response!.tables; track tbl.title) {
                <div class="inline-table-card">
                  <div class="inline-table-title">{{ tbl.title }}</div>
                  <div class="data-table-wrap">
                    <table class="data-table">
                      <thead>
                        <tr>
                          @for (col of tbl.columns; track col) {
                            <th>{{ col }}</th>
                          }
                        </tr>
                      </thead>
                      <tbody>
                        @for (r of tbl.rows; track $index) {
                          <tr>
                            @for (cell of r; track $index) {
                              <td>{{ cell }}</td>
                            }
                          </tr>
                        }
                      </tbody>
                    </table>
                  </div>
                </div>
              }
            }

            @if (turn.response?.citations?.length) {
              <div class="citations">
                <span class="muted">Sources:</span>
                @for (c of turn.response!.citations; track c.label + c.sourceUrl) {
                  <a class="citation-chip" [href]="c.sourceUrl" target="_blank" rel="noopener noreferrer">
                    {{ c.label }} ({{ c.sourceType }}) ↗
                  </a>
                }
              </div>
            }
          </div>
        }
      </div>

      <form class="chat-input-row" (ngSubmit)="submitForm()">
        <input
          type="text"
          [(ngModel)]="draft"
          name="draft"
          placeholder="Ask e.g.: What is Tesla's EBIT growth vs previous year, or how do EBIT and EBITDA look with 10% growth?"
          [disabled]="sending()"
        />
        <button class="btn btn-primary" type="submit" [disabled]="sending() || !draft.trim()">
          {{ sending() ? 'Thinking...' : 'Ask AI' }}
        </button>
      </form>
    </div>
  `,
  styles: [`
    .chat-container { display: flex; flex-direction: column; gap: 14px; }
    .chat-header h3 { margin: 0 0 4px; }
    .muted { color: var(--muted); font-size: 12px; margin: 0; }
    .starter-chips { display: flex; flex-wrap: wrap; gap: 8px; }
    .chip {
      background: var(--surface-elevated);
      color: var(--text);
      border: 1px solid var(--border);
      border-radius: 999px;
      padding: 6px 12px;
      font-size: 12px;
      cursor: pointer;
    }
    .chip:hover:not(:disabled) { border-color: var(--accent); }
    .messages { display: flex; flex-direction: column; gap: 12px; max-height: 540px; overflow-y: auto; padding-right: 4px; }
    .empty-chat { text-align: center; color: var(--muted); padding: 32px; border: 1px dashed var(--border); border-radius: 12px; font-size: 13px; }
    .turn { border: 1px solid var(--border); border-radius: 12px; padding: 14px; }
    .user-turn { background: rgba(59, 130, 246, 0.08); }
    .assistant-turn { background: var(--bg); }
    .turn-meta { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; margin-bottom: 8px; font-size: 12px; }
    .turn-body { white-space: pre-wrap; font-size: 13.5px; }
    .inline-table-card { margin-top: 12px; background: var(--surface); border: 1px solid var(--border); border-radius: 10px; padding: 10px 12px; }
    .inline-table-title { font-size: 12px; font-weight: 700; color: #93c5fd; margin-bottom: 6px; }
    .citations { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; margin-top: 10px; }
    .citation-chip {
      font-size: 11px;
      background: var(--surface-elevated);
      border: 1px solid var(--border);
      border-radius: 999px;
      padding: 3px 9px;
    }
    .link-btn { background: none; border: none; color: #60a5fa; cursor: pointer; font-size: 12px; padding: 0; margin-left: auto; }
    .chat-input-row { display: flex; gap: 10px; }
    .chat-input-row input { flex: 1; }
  `]
})
export class FinancialChatComponent {
  private readonly api = inject(FinancialApiService);

  @Output() traceUpdated = new EventEmitter<TraceStep[]>();
  @Output() inspectTrace = new EventEmitter<TraceStep[]>();

  draft = '';
  sending = signal(false);
  turns = signal<ChatTurn[]>([]);

  starterPrompts = [
    'What is Tesla revenue growth compared to previous year?',
    'Compare Tesla EBIT vs previous year with both years figures',
    'If there is 10% growth next year and next-next year, how will EBIT and EBITDA look?',
    'Show me Tesla historical annual financial statements'
  ];

  submitForm(): void {
    const q = this.draft.trim();
    if (!q) return;
    this.draft = '';
    this.sendPrompt(q);
  }

  sendPrompt(prompt: string): void {
    this.turns.update((list) => [...list, { role: 'user', text: prompt }]);
    this.sending.set(true);

    this.api.chat(prompt).subscribe({
      next: (res) => {
        this.turns.update((list) => [...list, { role: 'assistant', text: res.answerMarkdown, response: res }]);
        this.traceUpdated.emit(res.pipelineTrace);
        this.sending.set(false);
      },
      error: (err) => {
        const msg = err?.error?.detail ?? 'Request failed. Verify backend and PostgreSQL are running.';
        this.turns.update((list) => [...list, { role: 'assistant', text: msg }]);
        this.sending.set(false);
      }
    });
  }
}
