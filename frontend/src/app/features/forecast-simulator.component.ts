import { Component, Input, OnChanges, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import type { EChartsCoreOption } from 'echarts';
import { FinancialApiService } from '../core/services/financial-api.service';
import { FinancialStatementResponse, ForecastResponse } from '../core/models/financial.models';
import { EChartComponent } from '../shared/echart.component';
import { formatMoney } from '../shared/format.utils';

@Component({
  selector: 'app-forecast-simulator',
  standalone: true,
  imports: [CommonModule, FormsModule, EChartComponent],
  template: `
    <div class="card sim-header">
      <div>
        <h3>What-If Growth Simulator (EBIT &amp; EBITDA Projections)</h3>
        <p class="muted">
          Enter expected annual revenue growth (e.g., <strong>10%</strong> for next year and next-next year) to deterministically calculate projected key indicator accounts.
        </p>
      </div>

      <div class="sim-controls">
        <label>
          <span>Next Year Growth (%)</span>
          <input type="number" step="0.5" [(ngModel)]="year1GrowthPct" />
        </label>
        <label>
          <span>Year +2 (Next-Next Year) Growth (%)</span>
          <input type="number" step="0.5" [(ngModel)]="year2GrowthPct" />
        </label>
        <label>
          <span>Annual EBIT Margin Shift (bps)</span>
          <input type="number" step="25" [(ngModel)]="ebitMarginDeltaBps" />
        </label>
        <button class="btn btn-primary" (click)="simulate()" [disabled]="loading()">
          {{ loading() ? 'Calculating...' : 'Run Simulation' }}
        </button>
      </div>

      <div class="quick-presets">
        <span class="muted">Presets:</span>
        <button class="btn btn-secondary" (click)="applyPreset(10, 10, 0)">+10% / +10% (Base Margin)</button>
        <button class="btn btn-secondary" (click)="applyPreset(15, 20, 50)">Bull (+15% / +20%, +50 bps)</button>
        <button class="btn btn-secondary" (click)="applyPreset(-5, 5, -50)">Conservative (-5% / +5%)</button>
      </div>
    </div>

    @if (error()) {
      <div class="card error-card">{{ error() }}</div>
    }

    @if (forecast(); as f) {
      <div class="grid-two">
        <div class="card">
          <div class="section-head">
            <div>
              <h3>Projected Key Indicator Accounts</h3>
              <p class="muted">{{ f.assumptionsSummary }}</p>
            </div>
            <span class="pill pill-info">Deterministic Java Math</span>
          </div>

          <div class="data-table-wrap">
            <table class="data-table">
              <thead>
                <tr>
                  <th>Indicator Account</th>
                  <th class="num-col">Base FY{{ f.baseYear }}</th>
                  <th class="num-col">FY{{ f.year1 }} (+1 Yr)</th>
                  <th class="num-col">FY{{ f.year2 }} (+2 Yr)</th>
                </tr>
              </thead>
              <tbody>
                @for (row of f.rows; track row.metricCode) {
                  <tr [class.highlight-row]="row.metricCode === 'EBIT' || row.metricCode === 'EBITDA'">
                    <td>
                      <strong>{{ row.metricLabel }}</strong>
                      <div class="sub-code">Base margin: {{ row.baseMarginOfRevenuePct }}%</div>
                    </td>
                    <td class="num-col">{{ formatMoney(row.baseValue, row.unit) }}</td>
                    <td class="num-col">
                      <div><strong>{{ formatMoney(row.year1Value, row.unit) }}</strong></div>
                      <span class="pill" [ngClass]="row.year1GrowthPct >= 0 ? 'pill-up' : 'pill-down'">
                        {{ row.year1GrowthPct >= 0 ? '+' : '' }}{{ row.year1GrowthPct }}%
                      </span>
                    </td>
                    <td class="num-col">
                      <div><strong>{{ formatMoney(row.year2Value, row.unit) }}</strong></div>
                      <span class="pill" [ngClass]="row.year2GrowthPct >= 0 ? 'pill-up' : 'pill-down'">
                        {{ row.year2GrowthPct >= 0 ? '+' : '' }}{{ row.year2GrowthPct }}%
                      </span>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        </div>

        <div class="card">
          <h3>Projected Revenue, EBIT &amp; EBITDA ($B)</h3>
          <p class="muted">Visual comparison from Base FY{{ f.baseYear }} through FY{{ f.year2 }}</p>
          <app-echart [option]="forecastChartOption()" height="340px" />
        </div>
      </div>
    }
  `,
  styles: [`
    .sim-header { margin-bottom: 16px; }
    .sim-header h3 { margin: 0 0 4px; }
    .muted { color: var(--muted); font-size: 12px; margin: 0; }
    .sim-controls {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(190px, 1fr));
      gap: 12px;
      align-items: end;
      margin: 16px 0 12px;
    }
    .sim-controls label { display: flex; flex-direction: column; gap: 6px; font-size: 12px; color: var(--muted); }
    .quick-presets { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; }
    .grid-two { display: grid; grid-template-columns: 1.25fr 1fr; gap: 16px; }
    @media (max-width: 980px) { .grid-two { grid-template-columns: 1fr; } }
    .section-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 12px; margin-bottom: 12px; }
    .section-head h3 { margin: 0; font-size: 16px; }
    .sub-code { font-size: 11px; color: var(--muted); }
    .highlight-row { background: rgba(59, 130, 246, 0.08); }
    .error-card { color: #f87171; border-color: rgba(239, 68, 68, 0.4); margin-bottom: 16px; }
  `]
})
export class ForecastSimulatorComponent implements OnChanges {
  private readonly api = inject(FinancialApiService);

  @Input() statements: FinancialStatementResponse | null = null;

  year1GrowthPct = 10;
  year2GrowthPct = 10;
  ebitMarginDeltaBps = 0;

  loading = signal(false);
  error = signal<string | null>(null);
  forecast = signal<ForecastResponse | null>(null);

  formatMoney = formatMoney;

  ngOnChanges(): void {
    if ((this.statements?.years?.length ?? 0) > 0 && !this.forecast()) {
      this.simulate();
    }
  }

  applyPreset(y1: number, y2: number, bps: number): void {
    this.year1GrowthPct = y1;
    this.year2GrowthPct = y2;
    this.ebitMarginDeltaBps = bps;
    this.simulate();
  }

  simulate(): void {
    this.loading.set(true);
    this.error.set(null);
    this.api.simulateForecast({
      year1GrowthPct: Number(this.year1GrowthPct),
      year2GrowthPct: Number(this.year2GrowthPct),
      ebitMarginDeltaBps: Number(this.ebitMarginDeltaBps)
    }).subscribe({
      next: (res) => {
        this.forecast.set(res);
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(err?.error?.detail ?? 'Sync Tesla SEC EDGAR data first to run simulations.');
        this.loading.set(false);
      }
    });
  }

  forecastChartOption(): EChartsCoreOption {
    const f = this.forecast();
    if (!f) return {};
    const toB = (code: string) => {
      const r = f.rows.find((row) => row.metricCode === code);
      if (!r) return [0, 0, 0];
      return [
        Number((r.baseValue / 1_000_000_000).toFixed(2)),
        Number((r.year1Value / 1_000_000_000).toFixed(2)),
        Number((r.year2Value / 1_000_000_000).toFixed(2))
      ];
    };

    return {
      tooltip: { trigger: 'axis' },
      legend: { data: ['Revenue ($B)', 'EBIT ($B)', 'EBITDA ($B)'], textStyle: { color: '#98a6cc' } },
      grid: { left: 48, right: 20, top: 38, bottom: 28 },
      xAxis: {
        type: 'category',
        data: [`Base FY${f.baseYear}`, `Proj FY${f.year1}`, `Proj FY${f.year2}`],
        axisLabel: { color: '#98a6cc' }
      },
      yAxis: {
        type: 'value',
        axisLabel: { color: '#98a6cc', formatter: '${value}B' },
        splitLine: { lineStyle: { color: '#27355e' } }
      },
      series: [
        { name: 'Revenue ($B)', type: 'bar', data: toB('REVENUE'), itemStyle: { color: '#3b82f6', borderRadius: [4, 4, 0, 0] } },
        { name: 'EBIT ($B)', type: 'bar', data: toB('EBIT'), itemStyle: { color: '#22c55e', borderRadius: [4, 4, 0, 0] } },
        { name: 'EBITDA ($B)', type: 'bar', data: toB('EBITDA'), itemStyle: { color: '#f59e0b', borderRadius: [4, 4, 0, 0] } }
      ]
    };
  }
}
