import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  ChatResponse,
  FinancialStatementResponse,
  ForecastRequest,
  ForecastResponse,
  IngestionAudit,
  IngestionStatusResponse,
  YoYComparisonResponse
} from '../models/financial.models';

@Injectable({ providedIn: 'root' })
export class FinancialApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/v1';

  syncTesla(): Observable<IngestionAudit> {
    return this.http.post<IngestionAudit>(`${this.baseUrl}/ingest/tesla`, {});
  }

  getIngestionStatus(): Observable<IngestionStatusResponse> {
    return this.http.get<IngestionStatusResponse>(`${this.baseUrl}/ingest/status`);
  }

  getStatements(startYear?: number, endYear?: number): Observable<FinancialStatementResponse> {
    let params = new HttpParams();
    if (startYear != null) params = params.set('startYear', startYear);
    if (endYear != null) params = params.set('endYear', endYear);
    return this.http.get<FinancialStatementResponse>(`${this.baseUrl}/financials/statements`, { params });
  }

  compareYoY(metric: string, year?: number): Observable<YoYComparisonResponse> {
    let params = new HttpParams().set('metric', metric);
    if (year != null) params = params.set('year', year);
    return this.http.get<YoYComparisonResponse>(`${this.baseUrl}/financials/compare`, { params });
  }

  simulateForecast(request: ForecastRequest): Observable<ForecastResponse> {
    return this.http.post<ForecastResponse>(`${this.baseUrl}/forecast/simulate`, request);
  }

  chat(message: string): Observable<ChatResponse> {
    return this.http.post<ChatResponse>(`${this.baseUrl}/chat`, { message });
  }
}
