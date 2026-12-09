import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { FinancialApiService } from './financial-api.service';

describe('FinancialApiService', () => {
  let service: FinancialApiService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()]
    });
    service = TestBed.inject(FinancialApiService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('calls forecast simulate endpoint with growth percentages', () => {
    service.simulateForecast({ year1GrowthPct: 10, year2GrowthPct: 10, ebitMarginDeltaBps: 0 }).subscribe((res) => {
      expect(res.baseYear).toBe(2024);
      expect(res.rows.length).toBe(1);
    });

    const req = httpMock.expectOne('/api/v1/forecast/simulate');
    expect(req.request.method).toBe('POST');
    expect(req.request.body.year1GrowthPct).toBe(10);
    req.flush({
      baseYear: 2024,
      year1: 2025,
      year2: 2026,
      year1GrowthPct: 10,
      year2GrowthPct: 10,
      ebitMarginDeltaBps: 0,
      assumptionsSummary: 'test',
      rows: [
        {
          metricCode: 'EBITDA',
          metricLabel: 'EBITDA',
          unit: 'USD',
          baseValue: 100,
          year1Value: 110,
          year2Value: 121,
          year1Delta: 10,
          year2Delta: 11,
          year1GrowthPct: 10,
          year2GrowthPct: 10,
          baseMarginOfRevenuePct: 15,
          year1MarginOfRevenuePct: 15,
          year2MarginOfRevenuePct: 15
        }
      ]
    });
  });
});
