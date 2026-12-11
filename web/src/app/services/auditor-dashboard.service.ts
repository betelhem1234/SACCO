import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface AuditorKpiSummary {
  totalActivities: number;
  todayActivities: number;
  totalReversals: number;
  totalReversalsAmount: number;
  totalDeletes: number;
  afterHoursOperations: number;
  largeTransactionsCount: number;
  sodConflictsCount: number;
  trialBalanceBalanced: boolean;
  trialBalanceVariance: number;
  totalDebit: number;
  totalCredit: number;
  totalAuditLogs: number;
}

export interface RiskAlertItem {
  id: string;
  title: string;
  description: string;
  severity: 'CRITICAL' | 'WARNING' | 'INFO';
  category: 'REVERSAL' | 'SOD_VIOLATION' | 'AFTER_HOURS' | 'LARGE_TRANSACTION' | 'DELETION' | 'SYSTEM_SECURITY';
  username?: string;
  userFullName?: string;
  entityName?: string;
  entityId?: string;
  amount?: number;
  timestamp?: string;
  auditLogId?: string;
  status: 'NEW' | 'REVIEWED' | 'FLAGGED';
}

export interface ReconciliationItem {
  controlName: string;
  glAccountCode: string;
  glAccountName: string;
  subLedgerTotal: number;
  glAccountBalance: number;
  variance: number;
  status: 'BALANCED' | 'MISMATCH';
  lastChecked: string;
}

export interface OperatorRiskScore {
  userId?: string;
  username: string;
  userFullName: string;
  totalActions: number;
  reversalsCount: number;
  editsCount: number;
  deletesCount: number;
  afterHoursCount: number;
  riskTier: 'HIGH' | 'MEDIUM' | 'NORMAL';
  lastActive?: string;
}

export interface ActionDistribution {
  action: string;
  count: number;
  percentage: number;
}

export interface ModuleDistribution {
  module: string;
  count: number;
  percentage: number;
}

export interface AuditorDashboardResponse {
  kpis: AuditorKpiSummary;
  recentAlerts: RiskAlertItem[];
  reconciliations: ReconciliationItem[];
  topOperators: OperatorRiskScore[];
  actionBreakdown: ActionDistribution[];
  moduleBreakdown: ModuleDistribution[];
}

@Injectable({
  providedIn: 'root',
})
export class AuditorDashboardService {
  private http = inject(HttpClient);
  private apiUrl = '/sacco/api/auditor-dashboard';

  getDashboardData(startDate?: string, endDate?: string): Observable<AuditorDashboardResponse> {
    let params = new HttpParams();
    if (startDate) params = params.set('startDate', startDate);
    if (endDate) params = params.set('endDate', endDate);
    return this.http.get<AuditorDashboardResponse>(`${this.apiUrl}/summary`, { params });
  }

  getRiskAlerts(startDate?: string, endDate?: string): Observable<RiskAlertItem[]> {
    let params = new HttpParams();
    if (startDate) params = params.set('startDate', startDate);
    if (endDate) params = params.set('endDate', endDate);
    return this.http.get<RiskAlertItem[]>(`${this.apiUrl}/alerts`, { params });
  }

  getReconciliation(): Observable<ReconciliationItem[]> {
    return this.http.get<ReconciliationItem[]>(`${this.apiUrl}/reconciliation`);
  }

  getTopOperators(startDate?: string, endDate?: string): Observable<OperatorRiskScore[]> {
    let params = new HttpParams();
    if (startDate) params = params.set('startDate', startDate);
    if (endDate) params = params.set('endDate', endDate);
    return this.http.get<OperatorRiskScore[]>(`${this.apiUrl}/operators`, { params });
  }
}
