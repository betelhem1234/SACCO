import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface TransactionTypeInfo {
  type: string;
  name: string;
  displayName: string;
  description: string;
  defaultCategory?: string;
}

export interface LimitItem {
  id?: string;
  transactionType: string;
  transactionTypeName?: string;
  transactionTypeDescription?: string;
  maxAmount: number | null;
  unlimited?: boolean;
  isUnlimited?: boolean;
  currency?: string;
  active?: boolean;
  notes?: string;
}

export interface EffectiveLimit {
  transactionType: string;
  displayName: string;
  description: string;
  maxAmount: number | null;
  unlimited: boolean;
  currency: string;
  source: string; // USER_OVERRIDE, ROLE_DEFAULT, SUPER_ADMIN, UNRESTRICTED
}

export interface SetLimitsRequest {
  roleId?: string;
  userId?: string;
  limits: LimitItem[];
}

@Injectable({
  providedIn: 'root'
})
export class ApprovalLimitService {
  private http = inject(HttpClient);
  private baseUrl = '/sacco/api/approval-limits';

  getTransactionTypes(): Observable<TransactionTypeInfo[]> {
    return this.http.get<TransactionTypeInfo[]>(`${this.baseUrl}/transaction-types`);
  }

  getMyLimits(): Observable<EffectiveLimit[]> {
    return this.http.get<EffectiveLimit[]>(`${this.baseUrl}/my-limits`);
  }

  getRoleLimits(roleId: string): Observable<LimitItem[]> {
    return this.http.get<LimitItem[]>(`${this.baseUrl}/roles/${roleId}`);
  }

  setRoleLimits(roleId: string, limits: LimitItem[]): Observable<LimitItem[]> {
    return this.http.post<LimitItem[]>(`${this.baseUrl}/roles/${roleId}`, { roleId, limits });
  }

  getUserLimits(userId: string): Observable<EffectiveLimit[]> {
    return this.http.get<EffectiveLimit[]>(`${this.baseUrl}/users/${userId}`);
  }

  setUserLimits(userId: string, limits: LimitItem[]): Observable<EffectiveLimit[]> {
    return this.http.post<EffectiveLimit[]>(`${this.baseUrl}/users/${userId}`, { userId, limits });
  }

  deleteUserLimits(userId: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/users/${userId}`);
  }
}
