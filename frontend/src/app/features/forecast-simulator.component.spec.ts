import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { ForecastSimulatorComponent } from './forecast-simulator.component';
import { FinancialApiService } from '../core/services/financial-api.service';

describe('ForecastSimulatorComponent', () => {
  let fixture: ComponentFixture<ForecastSimulatorComponent>;
  let component: ForecastSimulatorComponent;
  let apiSpy: jasmine.SpyObj<FinancialApiService>;

  beforeEach(async () => {
    apiSpy = jasmine.createSpyObj('FinancialApiService', ['simulateForecast']);
    apiSpy.simulateForecast.and.returnValue(
      of({
        baseYear: 2024,
        year1: 2025,
        year2: 2026,
        year1GrowthPct: 10,
        year2GrowthPct: 10,
        ebitMarginDeltaBps: 0,
        assumptionsSummary: '+10% growth',
        rows: [
          {
            metricCode: 'EBIT',
            metricLabel: 'Operating Income (EBIT)',
            unit: 'USD',
            baseValue: 7_000_000_000,
            year1Value: 7_700_000_000,
            year2Value: 8_470_000_000,
            year1Delta: 700_000_000,
            year2Delta: 770_000_000,
            year1GrowthPct: 10,
            year2GrowthPct: 10,
            baseMarginOfRevenuePct: 7.2,
            year1MarginOfRevenuePct: 7.2,
            year2MarginOfRevenuePct: 7.2
          },
          {
            metricCode: 'EBITDA',
            metricLabel: 'EBITDA (EBIT + D&A)',
            unit: 'USD',
            baseValue: 12_000_000_000,
            year1Value: 13_200_000_000,
            year2Value: 14_520_000_000,
            year1Delta: 1_200_000_000,
            year2Delta: 1_320_000_000,
            year1GrowthPct: 10,
            year2GrowthPct: 10,
            baseMarginOfRevenuePct: 12.3,
            year1MarginOfRevenuePct: 12.3,
            year2MarginOfRevenuePct: 12.3
          }
        ]
      })
    );

    await TestBed.configureTestingModule({
      imports: [ForecastSimulatorComponent],
      providers: [{ provide: FinancialApiService, useValue: apiSpy }]
    }).compileComponents();

    fixture = TestBed.createComponent(ForecastSimulatorComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('renders projected EBIT and EBITDA rows when simulate() is triggered', () => {
    component.simulate();
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent as string;
    expect(apiSpy.simulateForecast).toHaveBeenCalled();
    expect(text).toContain('Operating Income (EBIT)');
    expect(text).toContain('EBITDA (EBIT + D&A)');
    expect(text).toContain('$13.20B');
  });
});
