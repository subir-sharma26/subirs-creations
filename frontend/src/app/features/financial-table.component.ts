import { Component, Input, OnChanges, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import type { EChartsCoreOption } from 'echarts';
import { FinancialApiService } from '../core/services/financial-api.service';
import {
  FinancialStatementResponse,
  YoYComparisonResponse
} from '../core/models/financial.models';
import { EChartComponent } from '../shared/echart.component';
import { formatMoney } from '../shared/format.utils';

@Component({
  selector: 'app-financial-table',
  standalone: true,
  imports: [CommonModule, FormsModule, EChartComponent],
  template: `
    @if (!statements || statements.years.length === 0) {
      <div class="card empty-state">
        <h3>No Tesla SEC data loaded yet</h3>
        <p>Click <strong>Sync SEC EDGAR Data</strong> in the header to fetch official Tesla 10-K financials into PostgreSQL.</p>
      </div>
    } @else {
      <!-- KPI Strip -->
      <div class="kpi-grid">
        @for (kpi of kpiCards(); track kpi.code) {
          <div class="card kpi-card">
            <div class="kpi-label">{{ kpi.label }} (FY{{ latestYear() }})</div>
            <div class="kpi-value">{{ formatMoney(kpi.value, kpi.unit) }}</div>
            @if (kpi.yoy) {
              <span class="pill" [ngClass]="{
                'pill-up': kpi.yoy.direction === 'UP',
                'pill-down': kpi.yoy.direction === 'DOWN',
                'pill-flat': kpi.yoy.direction === 'FLAT'
              }">
                {{ kpi.yoy.formattedText }} YoY
              </span>
            }
          </div>
        }
      </div>

      <!-- Historical Trend Chart + YoY Comparator -->
      <div class="grid-two">
        <div class="card">
          <div class="section-head">
            <div>
              <h3>Revenue, EBIT &amp; EBITDA Trend</h3>
              <p class="muted">Official SEC XBRL annual performance ($ Billions)</p>
            </div>
          </div>
          <app-echart [option]="trendChartOption()" height="300px" />
        </div>

        <div class="card">
          <div class="section-head">
            <div>
              <h3>YoY Growth Comparator</h3>
              <p class="muted">Compare any Tesla indicator against the previous fiscal year</p>
            </div>
          </div>

          <div class="compare-controls">
            <label>
              <span>Metric</span>
              <select [(ngModel)]="selectedMetric" (ngModelChange)="runCompare()">
                <option value="REVENUE">Total Revenue</option>
                <option value="GROSS_PROFIT">Gross Profit</option>
                <option value="EBIT">Operating Income (EBIT)</option>
                <option value="EBITDA">EBITDA (EBIT + D&amp;A)</option>
                <option value="NET_INCOME">Net Income</option>
                <option value="FREE_CASH_FLOW">Free Cash Flow</option>
              </select>
            </label>
            <label>
              <span>Target Year</span>
              <select [(ngModel)]="selectedYear" (ngModelChange)="runCompare()">
                @for (y of comparableYears(); track y) {
                  <option [ngValue]="y">FY{{ y }} vs FY{{ y - 1 }}</option>
                }
              </select>
            </label>
          </div>

          @if (comparison(); as cmp) {
            <div class="compare-result">
              <div class="compare-row">
                <div class="compare-box">
                  <span class="muted">FY{{ cmp.previousYear }}</span>
                  <strong>{{ formatMoney(cmp.previousValue, cmp.unit) }}</strong>
                </div>
                <div class="compare-arrow">→</div>
                <div class="compare-box">
                  <span class="muted">FY{{ cmp.currentYear }}</span>
                  <strong>{{ formatMoney(cmp.currentValue, cmp.unit) }}</strong>
                </div>
              </div>
              <div class="compare-badge-row">
                <span class="pill big-pill" [ngClass]="{
                  'pill-up': cmp.direction === 'UP',
                  'pill-down': cmp.direction === 'DOWN',
                  'pill-flat': cmp.direction === 'FLAT'
                }">
                  {{ cmp.formattedChange }}
                </span>
                <span class="muted">Delta: {{ formatMoney(cmp.absoluteDelta, cmp.unit) }}</span>
              </div>
            </div>
          } @else if (compareError()) {
            <p class="error-text">{{ compareError() }}</p>
          }
        </div>
      </div>

      <!-- Full Multi-Year SEC Statement Table -->
      <div class="card">
        <div class="section-head">
          <div>
            <h3>Tesla Annual Financial Statements (PostgreSQL Verified)</h3>
            <p class="muted">Values in USD ($B / $M). YoY % badges show signed growth vs. prior year.</p>
          </div>
          <span class="pill pill-info">SEC EDGAR XBRL</span>
        </div>

        <div class="data-table-wrap">
          <table class="data-table">
            <thead>
              <tr>
                <th>Account / Indicator</th>
                <th>Source</th>
                @for (y of statements.years; track y) {
                  <th class="num-col">FY{{ y }}</th>
                }
              </tr>
            </thead>
            <tbody>
              @for (row of statements.rows; track row.metricCode) {
                <tr>
                  <td>
                    <strong>{{ row.metricLabel }}</strong>
                    <div class="sub-code">{{ row.metricCode }}</div>
                  </td>
                  <td>
                    <span class="pill" [ngClass]="row.calculationType === 'REPORTED' ? 'pill-info' : 'pill-warn'">
                      {{ row.calculationType === 'REPORTED' ? 'SEC 10-K' : 'DERIVED' }}
                    </span>
                  </td>
                  @for (y of statements.years; track y) {
                    <td class="num-col">
                      <div>{{ formatMoney(row.valuesByYear[y], row.unit) }}</div>
                      @if (row.yoyByYear[y]; as badge) {
                        <span class="pill" [ngClass]="{
                          'pill-up': badge.direction === 'UP',
                          'pill-down': badge.direction === 'DOWN',
                          'pill-flat': badge.direction === 'FLAT'
                        }">
                          {{ badge.formattedText }}
                        </span>
                      }
                    </td>
                  }
                </tr>
              }
            </tbody>
          </table>
        </div>
      </div>
    }
  `,
  styles: [`
    .empty-state { text-align: center; padding: 48px 24px; }
    .kpi-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(210px, 1fr)); gap: 14px; margin-bottom: 16px; }
    .kpi-label { font-size: 12px; color: var(--muted); font-weight: 600; }
    .kpi-value { font-size: 24px; font-weight: 700; margin: 6px 0; }
    .grid-two { display: grid; grid-template-columns: 1.35fr 1fr; gap: 16px; margin-bottom: 16px; }
    @media (max-width: 980px) { .grid-two { grid-template-columns: 1fr; } }
    .section-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 12px; margin-bottom: 12px; }
    .section-head h3 { margin: 0; font-size: 16px; }
    .muted { color: var(--muted); font-size: 12px; margin: 2px 0 0; }
    .sub-code { font-size: 11px; color: var(--muted); }
    .compare-controls { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; margin-bottom: 16px; }
    .compare-controls label { display: flex; flex-direction: column; gap: 5px; font-size: 12px; color: var(--muted); }
    .compare-result { background: var(--bg); border: 1px solid var(--border); border-radius: 12px; padding: 16px; }
    .compare-row { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
    .compare-box { display: flex; flex-direction: column; gap: 4px; }
    .compare-box strong { font-size: 20px; }
    .compare-arrow { font-size: 20px; color: var(--muted); }
    .compare-badge-row { display: flex; align-items: center; justify-content: space-between; margin-top: 14px; padding-top: 12px; border-top: 1px solid var(--border); }
    .big-pill { font-size: 13px; padding: 5px 12px; }
    .error-text { color: #f87171; font-size: 13px; }
  `]
})
export class FinancialTableComponent implements OnChanges {
  private readonly api = inject(FinancialApiService);

  @Input() statements: FinancialStatementResponse | null = null;

  selectedMetric = 'REVENUE';
  selectedYear: number | undefined;
  comparison = signal<YoYComparisonResponse | null>(null);
  compareError = signal<string | null>(null);

  formatMoney = formatMoney;

  ngOnChanges(): void {
    const years = this.comparableYears();
    if (years.length > 0 && (!this.selectedYear || !years.includes(this.selectedYear))) {
      this.selectedYear = years[years.length - 1];
      this.runCompare();
    }
  }

  latestYear(): number {
    const years = this.statements?.years ?? [];
    return years[years.length - 1] ?? 0;
  }

  comparableYears(): number[] {
    const years = this.statements?.years ?? [];
    return years.length > 1 ? years.slice(1) : [];
  }

  kpiCards() {
    const y = this.latestYear();
    const targets = ['REVENUE', 'EBIT', 'EBITDA', 'NET_INCOME'];
    return (this.statements?.rows ?? [])
      .filter((r) => targets.includes(r.metricCode))
      .map((r) => ({
        code: r.metricCode,
        label: r.metricLabel,
        unit: r.unit,
        value: r.valuesByYear[y],
        yoy: r.yoyByYear[y]
      }));
  }

  runCompare(): void {
    if (!this.selectedYear) return;
    this.compareError.set(null);
    this.api.compareYoY(this.selectedMetric, this.selectedYear).subscribe({
      next: (res) => this.comparison.set(res),
      error: (err) => this.compareError.set(err?.error?.detail ?? 'Comparison unavailable for selected period')
    });
  }

  trendChartOption(): EChartsCoreOption {
    const years = this.statements?.years ?? [];
    const findSeries = (code: string) => {
      const row = this.statements?.rows.find((r) => r.metricCode === code);
      return years.map((y) => {
        const val = row?.valuesByYear[y];
        return val != null ? Number((val / 1_000_000_000).toFixed(2)) : 0;
      });
    };

    return {
      tooltip: { trigger: 'axis' },
      legend: { data: ['Revenue ($B)', 'EBIT ($B)', 'EBITDA ($B)'], textStyle: { color: '#98a6cc' } },
      grid: { left: 48, right: 20, top: 38, bottom: 28 },
      xAxis: {
        type: 'category',
        data: years.map((y) => `FY${y}`),
        axisLabel: { color: '#98a6cc' }
      },
      yAxis: {
        type: 'value',
        axisLabel: { color: '#98a6cc', formatter: '${value}B' },
        splitLine: { lineStyle: { color: '#27355e' } }
      },
      series: [
        { name: 'Revenue ($B)', type: 'bar', data: findSeries('REVENUE'), itemStyle: { color: '#3b82f6', borderRadius: [4, 4, 0, 0] } },
        { name: 'EBIT ($B)', type: 'line', smooth: true, data: findSeries('EBIT'), itemStyle: { color: '#22c55e' } },
        { name: 'EBITDA ($B)', type: 'line', smooth: true, data: findSeries('EBITDA'), itemStyle: { color: '#f59e0b' } }
      ]
    };
  }
}
