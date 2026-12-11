import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { AuditLog, AuditLogFilter, AuditLogStats } from '@sacco/shared-models';

export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
  first: boolean;
  last: boolean;
  empty: boolean;
}

@Injectable({
  providedIn: 'root',
})
export class AuditLogService {
  private http = inject(HttpClient);
  private apiUrl = '/sacco/api/audit-logs';

  getLogs(filter: AuditLogFilter = {}): Observable<PageResponse<AuditLog>> {
    let params = new HttpParams()
      .set('page', String(filter.page ?? 0))
      .set('size', String(filter.size ?? 20))
      .set('sortBy', filter.sortBy ?? 'timestamp')
      .set('direction', filter.direction ?? 'desc');

    if (filter.action && filter.action !== 'ALL') {
      params = params.set('action', filter.action);
    }
    if (filter.module && filter.module !== 'ALL') {
      params = params.set('module', filter.module);
    }
    if (filter.userId) {
      params = params.set('userId', filter.userId);
    }
    if (filter.search && filter.search.trim()) {
      params = params.set('search', filter.search.trim());
    }
    if (filter.startDate) {
      params = params.set('startDate', filter.startDate);
    }
    if (filter.endDate) {
      params = params.set('endDate', filter.endDate);
    }

    return this.http.get<PageResponse<AuditLog>>(this.apiUrl, { params });
  }

  getStats(): Observable<AuditLogStats> {
    return this.http.get<AuditLogStats>(`${this.apiUrl}/stats`);
  }

  getLogById(id: string): Observable<AuditLog> {
    return this.http.get<AuditLog>(`${this.apiUrl}/${id}`);
  }

  logActivity(
    action: string,
    module: string,
    description: string,
    entityName?: string,
    entityId?: string,
    details?: string
  ): Observable<{ status: string }> {
    return this.http.post<{ status: string }>(`${this.apiUrl}/activity`, {
      action,
      module,
      description,
      entityName,
      entityId,
      details,
    });
  }

  logPrint(module: string, reportName: string, details?: string): void {
    this.logActivity(
      'PRINT',
      module,
      `Printed ${reportName}`,
      reportName,
      undefined,
      details
    ).subscribe({
      error: () => {}, // silent fail for client telemetry
    });
  }

  logExport(module: string, exportType: string, reportName: string): void {
    this.logActivity(
      'EXPORT',
      module,
      `Exported ${reportName} to ${exportType.toUpperCase()}`,
      reportName,
      undefined,
      `Format: ${exportType}`
    ).subscribe({
      error: () => {},
    });
  }
}
