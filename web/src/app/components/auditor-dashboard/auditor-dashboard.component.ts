import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterModule, Router } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatTooltipModule } from '@angular/material/tooltip';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatDialogModule } from '@angular/material/dialog';
import {
  AuditorDashboardService,
  AuditorDashboardResponse,
  RiskAlertItem,
  ReconciliationItem,
  OperatorRiskScore,
} from '../../services/auditor-dashboard.service';
import { AuditLogService } from '../../services/audit-log.service';
import { AuditLog } from '@sacco/shared-models';

export interface PropertyItem {
  key: string;
  label: string;
  value: string;
  raw: any;
  type: 'status' | 'currency' | 'date' | 'uuid' | 'boolean' | 'empty' | 'text';
  secondaryValue?: string;
}

export interface FieldDiffItem {
  key: string;
  label: string;
  oldVal: string;
  newVal: string;
  rawOld: any;
  rawNew: any;
  changed: boolean;
  type: 'status' | 'currency' | 'date' | 'uuid' | 'boolean' | 'empty' | 'text';
}

@Component({
  selector: 'app-auditor-dashboard',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    RouterModule,
    MatButtonModule,
    MatIconModule,
    MatTooltipModule,
    MatProgressSpinnerModule,
    MatDialogModule,
  ],
  templateUrl: './auditor-dashboard.component.html',
  styleUrls: ['./auditor-dashboard.component.css'],
})
export class AuditorDashboardComponent implements OnInit {
  private auditorService = inject(AuditorDashboardService);
  private auditLogService = inject(AuditLogService);
  private router = inject(Router);

  loading = true;
  data: AuditorDashboardResponse | null = null;

  // Date Filters
  activeDatePreset: 'today' | '7days' | 'month' | 'quarter' | 'all' = '7days';
  startDate = '';
  endDate = '';

  // Alert Filters
  selectedAlertCategory: string = 'ALL';
  alertSearchTerm: string = '';

  // Reviewed Alerts Tracking
  reviewedAlertIds = new Set<string>();

  // Inspection Modal State
  selectedLog: AuditLog | null = null;
  detailModalOpen = false;
  activeModalTab: 'structured' | 'raw' = 'structured';
  showOnlyModified = false;
  propertySearchTerm = '';
  copiedPropKey: string | null = null;
  copiedEntityId = false;
  copySuccess = false;

  ngOnInit(): void {
    this.setQuickDate('7days');
  }

  loadDashboard(): void {
    this.loading = true;
    this.auditorService.getDashboardData(this.startDate, this.endDate).subscribe({
      next: (res) => {
        this.data = res;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      },
    });
  }

  setQuickDate(preset: 'today' | '7days' | 'month' | 'quarter' | 'all'): void {
    this.activeDatePreset = preset;
    const now = new Date();

    if (preset === 'today') {
      const todayStr = now.toISOString().split('T')[0];
      this.startDate = todayStr;
      this.endDate = todayStr;
    } else if (preset === '7days') {
      const past = new Date();
      past.setDate(now.getDate() - 7);
      this.startDate = past.toISOString().split('T')[0];
      this.endDate = now.toISOString().split('T')[0];
    } else if (preset === 'month') {
      const firstDay = new Date(now.getFullYear(), now.getMonth(), 1);
      this.startDate = firstDay.toISOString().split('T')[0];
      this.endDate = now.toISOString().split('T')[0];
    } else if (preset === 'quarter') {
      const pastQuarter = new Date();
      pastQuarter.setDate(now.getDate() - 90);
      this.startDate = pastQuarter.toISOString().split('T')[0];
      this.endDate = now.toISOString().split('T')[0];
    } else {
      this.startDate = '';
      this.endDate = '';
    }

    this.loadDashboard();
  }

  applyCustomDate(): void {
    this.activeDatePreset = 'all';
    this.loadDashboard();
  }

  // Anomaly & Alert Helpers
  get filteredAlerts(): RiskAlertItem[] {
    if (!this.data?.recentAlerts) return [];
    let list = this.data.recentAlerts;

    if (this.selectedAlertCategory !== 'ALL') {
      if (this.selectedAlertCategory === 'CRITICAL') {
        list = list.filter((a) => a.severity === 'CRITICAL');
      } else if (this.selectedAlertCategory === 'WARNING') {
        list = list.filter((a) => a.severity === 'WARNING');
      } else {
        list = list.filter((a) => a.category === this.selectedAlertCategory);
      }
    }

    if (this.alertSearchTerm.trim()) {
      const q = this.alertSearchTerm.toLowerCase().trim();
      list = list.filter(
        (a) =>
          a.title.toLowerCase().includes(q) ||
          a.description.toLowerCase().includes(q) ||
          (a.username && a.username.toLowerCase().includes(q)) ||
          (a.entityName && a.entityName.toLowerCase().includes(q)) ||
          (a.entityId && a.entityId.toLowerCase().includes(q))
      );
    }

    return list;
  }

  get criticalAlertCount(): number {
    return (this.data?.recentAlerts || []).filter((a) => a.severity === 'CRITICAL').length;
  }

  get warningAlertCount(): number {
    return (this.data?.recentAlerts || []).filter((a) => a.severity === 'WARNING').length;
  }

  get outOfBalanceCount(): number {
    return (this.data?.reconciliations || []).filter((r) => r.status !== 'BALANCED').length;
  }

  markAlertReviewed(alertId: string, event: Event): void {
    event.stopPropagation();
    if (this.reviewedAlertIds.has(alertId)) {
      this.reviewedAlertIds.delete(alertId);
    } else {
      this.reviewedAlertIds.add(alertId);
    }
  }

  isAlertReviewed(alertId: string): boolean {
    return this.reviewedAlertIds.has(alertId);
  }

  // Inspection Modal Launch
  inspectAlert(alert: RiskAlertItem): void {
    if (alert.auditLogId) {
      this.auditLogService.getLogById(alert.auditLogId).subscribe({
        next: (log) => this.openDetails(log),
        error: () => this.openSyntheticLog(alert),
      });
    } else {
      this.openSyntheticLog(alert);
    }
  }

  openSyntheticLog(alert: RiskAlertItem): void {
    const synLog: AuditLog = {
      id: alert.id,
      action: alert.category || 'INSPECTION',
      module: alert.entityName || 'AUDIT',
      entityName: alert.entityName || 'Entity Record',
      entityId: alert.entityId || alert.id,
      description: alert.description,
      username: alert.username || 'System',
      userFullName: alert.userFullName,
      timestamp: alert.timestamp || new Date().toISOString(),
      status: 'SUCCESS',
      newValues: alert.amount ? `amount=${alert.amount}, title=${alert.title}` : undefined,
    };
    this.openDetails(synLog);
  }

  openDetails(log: AuditLog): void {
    this.selectedLog = log;
    this.activeModalTab = 'structured';
    this.showOnlyModified = false;
    this.propertySearchTerm = '';
    this.copiedPropKey = null;
    this.detailModalOpen = true;
  }

  closeDetails(): void {
    this.detailModalOpen = false;
    this.selectedLog = null;
    this.copySuccess = false;
    this.propertySearchTerm = '';
    this.copiedPropKey = null;
  }

  // Navigation shortcuts
  jumpToAuditLogs(action?: string, category?: string): void {
    const queryParams: any = {};
    if (action) queryParams.action = action;
    if (category) queryParams.module = category;
    if (this.startDate) queryParams.startDate = this.startDate;
    if (this.endDate) queryParams.endDate = this.endDate;
    this.router.navigate(['/audit-logs'], { queryParams });
  }

  jumpToTrialBalance(): void {
    this.router.navigate(['/finance/trial-balance']);
  }

  jumpToGeneralLedger(): void {
    this.router.navigate(['/finance/general-ledger']);
  }

  printAuditDossier(): void {
    this.auditLogService.logPrint('AUDIT_DASHBOARD', 'Supervisory Audit Dossier Report');
    window.print();
  }

  // Row-by-Row Parser & Formatting Engine
  parseJavaToString(str: string): Record<string, any> | null {
    if (!str) return null;
    const trimmed = str.trim();
    const classMatch = trimmed.match(/^[A-Za-z0-9_$.]*\s*\(([\s\S]*)\)$/);
    const content = classMatch ? classMatch[1] : trimmed;

    if (!content.includes('=')) return null;

    const result: Record<string, any> = {};
    let key = '';
    let value = '';
    let isParsingKey = true;
    let parenDepth = 0;
    let braceDepth = 0;
    let bracketDepth = 0;
    let inQuote = false;
    let quoteChar = '';

    for (let i = 0; i < content.length; i++) {
      const char = content[i];

      if ((char === '"' || char === "'") && (i === 0 || content[i - 1] !== '\\')) {
        if (!inQuote) {
          inQuote = true;
          quoteChar = char;
        } else if (char === quoteChar) {
          inQuote = false;
        }
      }

      if (!inQuote) {
        if (char === '(') parenDepth++;
        else if (char === ')') parenDepth--;
        else if (char === '{') braceDepth++;
        else if (char === '}') braceDepth--;
        else if (char === '[') bracketDepth++;
        else if (char === ']') bracketDepth--;
      }

      const atTopLevel = !inQuote && parenDepth === 0 && braceDepth === 0 && bracketDepth === 0;

      if (atTopLevel && isParsingKey && char === '=') {
        isParsingKey = false;
        continue;
      }

      if (atTopLevel && !isParsingKey && char === ',') {
        const remainder = content.slice(i + 1);
        const isNextField = /^\s*[A-Za-z0-9_$.]+\s*=/.test(remainder);
        if (isNextField) {
          const k = key.trim();
          if (k) {
            result[k] = this.parseJavaValue(value.trim());
          }
          key = '';
          value = '';
          isParsingKey = true;
          continue;
        }
      }

      if (isParsingKey) {
        key += char;
      } else {
        value += char;
      }
    }

    const finalKey = key.trim();
    if (finalKey && !isParsingKey) {
      result[finalKey] = this.parseJavaValue(value.trim());
    }

    return Object.keys(result).length > 0 ? result : null;
  }

  private parseJavaValue(val: string): any {
    if (val === '' || val === 'null') return null;
    if (val === 'true') return true;
    if (val === 'false') return false;

    if (/^[A-Za-z0-9_$.]*\s*\(.*\)$/.test(val)) {
      const nested = this.parseJavaToString(val);
      if (nested) return nested;
    }

    if (/^-?\d+(\.\d+)?$/.test(val)) {
      const num = Number(val);
      if (!isNaN(num)) return num;
    }

    if ((val.startsWith('"') && val.endsWith('"')) || (val.startsWith("'") && val.endsWith("'"))) {
      return val.slice(1, -1);
    }

    return val;
  }

  parseJson(str?: string): any {
    if (!str) return null;
    const trimmed = str.trim();
    if (!trimmed) return null;

    if ((trimmed.startsWith('{') && trimmed.endsWith('}')) || (trimmed.startsWith('[') && trimmed.endsWith(']'))) {
      try {
        return JSON.parse(trimmed);
      } catch {}
    }

    const javaParsed = this.parseJavaToString(trimmed);
    if (javaParsed) return javaParsed;

    try {
      return JSON.parse(trimmed);
    } catch {
      return null;
    }
  }

  formatKeyLabel(key: string): string {
    if (!key) return '';
    const acronyms: Record<string, string> = {
      id: 'ID',
      ftp: 'FTP',
      ip: 'IP',
      url: 'URL',
      uuid: 'UUID',
      api: 'API',
      sacco: 'SACCO',
    };

    const words = key
      .replace(/([A-Z])/g, ' $1')
      .replace(/[_-]/g, ' ')
      .trim()
      .split(/\s+/);

    return words
      .map((w) => {
        const lower = w.toLowerCase();
        if (acronyms[lower]) return acronyms[lower];
        return w.charAt(0).toUpperCase() + w.slice(1).toLowerCase();
      })
      .join(' ');
  }

  determineValueType(val: any, key: string = ''): PropertyItem['type'] {
    if (val === null || val === undefined || val === '') return 'empty';
    if (typeof val === 'boolean') return 'boolean';

    const lowerKey = (key || '').toLowerCase();

    if (
      lowerKey === 'status' ||
      (typeof val === 'string' &&
        ['PENDING', 'APPROVED', 'REJECTED', 'ACTIVE', 'INACTIVE', 'COMPLETED', 'CANCELLED', 'PAID', 'SUCCESS', 'FAILED', 'REVERSED'].includes(
          val.toUpperCase()
        ))
    ) {
      return 'status';
    }

    if (
      lowerKey.includes('amount') ||
      lowerKey.includes('balance') ||
      lowerKey.includes('fee') ||
      lowerKey.includes('price') ||
      lowerKey.includes('penalty') ||
      lowerKey.includes('interest')
    ) {
      if (typeof val === 'number' || (typeof val === 'string' && /^-?\d+(\.\d+)?$/.test(val))) {
        return 'currency';
      }
    }

    if (lowerKey.includes('date') || lowerKey.endsWith('at') || lowerKey.includes('time')) {
      return 'date';
    }

    if (typeof val === 'number' && val >= 1000000000000 && val <= 2500000000000) {
      return 'date';
    }

    if (typeof val === 'string') {
      const trimmed = val.trim();
      if (/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(trimmed)) {
        return 'uuid';
      }
    }

    return 'text';
  }

  formatValue(val: any, key: string = ''): string {
    if (val === null || val === undefined || val === '') return '—';
    if (typeof val === 'boolean') return val ? 'True' : 'False';

    const type = this.determineValueType(val, key);

    if (type === 'currency') {
      const num = typeof val === 'number' ? val : Number(val);
      if (!isNaN(num)) {
        return 'ETB ' + num.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
      }
    }

    if (type === 'date') {
      let dateObj: Date | null = null;
      if (typeof val === 'number') {
        dateObj = new Date(val);
      } else if (typeof val === 'string') {
        if (/^\d{12,13}$/.test(val.trim())) {
          dateObj = new Date(Number(val.trim()));
        } else {
          const parsed = new Date(val);
          if (!isNaN(parsed.getTime())) dateObj = parsed;
        }
      }
      if (dateObj && !isNaN(dateObj.getTime())) {
        return dateObj.toLocaleDateString('en-US', {
          year: 'numeric',
          month: 'short',
          day: 'numeric',
          hour: '2-digit',
          minute: '2-digit',
        });
      }
    }

    if (typeof val === 'object') {
      try {
        return JSON.stringify(val, null, 2);
      } catch {
        return String(val);
      }
    }

    return String(val);
  }

  getSecondaryValue(val: any, key: string = ''): string | undefined {
    const type = this.determineValueType(val, key);
    if (type === 'date') {
      if (typeof val === 'number' && val >= 1000000000000) return String(val);
      if (typeof val === 'string' && /^\d{12,13}$/.test(val.trim())) return val.trim();
    }
    return undefined;
  }

  getProperties(jsonStr?: string): PropertyItem[] {
    const parsed = this.parseJson(jsonStr);
    if (!parsed || typeof parsed !== 'object') return [];

    if (Array.isArray(parsed)) {
      if (parsed.length === 1 && typeof parsed[0] === 'object') {
        return this.getPropertiesFromObject(parsed[0]);
      }
      return parsed.map((item, idx) => ({
        key: `item_${idx + 1}`,
        label: `Item #${idx + 1}`,
        value: this.formatValue(item),
        raw: item,
        type: typeof item === 'object' ? 'text' : this.determineValueType(item, `item_${idx + 1}`),
      }));
    }

    return this.getPropertiesFromObject(parsed);
  }

  private getPropertiesFromObject(obj: Record<string, any>): PropertyItem[] {
    return Object.keys(obj).map((key) => {
      const val = obj[key];
      const type = this.determineValueType(val, key);
      return {
        key,
        label: this.formatKeyLabel(key),
        value: this.formatValue(val, key),
        raw: val,
        type,
        secondaryValue: this.getSecondaryValue(val, key),
      };
    });
  }

  getFilteredProperties(jsonStr?: string): PropertyItem[] {
    const props = this.getProperties(jsonStr);
    if (!this.propertySearchTerm.trim()) return props;
    const q = this.propertySearchTerm.trim().toLowerCase();
    return props.filter(
      (p) =>
        p.key.toLowerCase().includes(q) ||
        p.label.toLowerCase().includes(q) ||
        p.value.toLowerCase().includes(q)
    );
  }

  copyPropertyValue(val: string, key: string, event?: Event): void {
    if (event) event.stopPropagation();
    if (!val || val === '—') return;
    navigator.clipboard.writeText(val).then(() => {
      this.copiedPropKey = key;
      setTimeout(() => (this.copiedPropKey = null), 2000);
    });
  }

  copyEntityId(id?: string, event?: Event): void {
    if (event) event.stopPropagation();
    if (!id) return;
    navigator.clipboard.writeText(id).then(() => {
      this.copiedEntityId = true;
      setTimeout(() => (this.copiedEntityId = false), 2000);
    });
  }

  copyToClipboard(text?: string): void {
    if (!text) return;
    navigator.clipboard.writeText(text).then(() => {
      this.copySuccess = true;
      setTimeout(() => (this.copySuccess = false), 2000);
    });
  }

  copyPropertiesAsJson(jsonStr?: string): void {
    const parsed = this.parseJson(jsonStr);
    if (!parsed) return;
    this.copyToClipboard(JSON.stringify(parsed, null, 2));
  }

  formatJson(val?: string): string {
    if (!val) return '—';
    const parsed = this.parseJson(val);
    if (parsed) return JSON.stringify(parsed, null, 2);
    return val;
  }

  getStatusBadgeClass(status?: string): string {
    const s = (status || '').toUpperCase();
    if (s.includes('PENDING') || s.includes('DRAFT') || s.includes('WAITING')) {
      return 'bg-amber-100 text-amber-900 border border-amber-300';
    }
    if (s.includes('APPROV') || s.includes('ACTIVE') || s.includes('SUCCESS') || s.includes('COMPLET') || s.includes('PAID')) {
      return 'bg-emerald-100 text-emerald-900 border border-emerald-300';
    }
    if (s.includes('REJECT') || s.includes('FAIL') || s.includes('CANCEL')) {
      return 'bg-rose-100 text-rose-900 border border-rose-300';
    }
    if (s.includes('REVERSE')) {
      return 'bg-purple-100 text-purple-900 border border-purple-300';
    }
    return 'bg-slate-100 text-slate-800 border border-slate-300';
  }

  getStatusDotClass(status?: string): string {
    const s = (status || '').toUpperCase();
    if (s.includes('PENDING') || s.includes('DRAFT')) return 'bg-amber-500';
    if (s.includes('APPROV') || s.includes('ACTIVE') || s.includes('SUCCESS') || s.includes('PAID')) return 'bg-emerald-500';
    if (s.includes('REJECT') || s.includes('FAIL')) return 'bg-rose-500';
    if (s.includes('REVERSE')) return 'bg-purple-500';
    return 'bg-slate-400';
  }

  getUserInitials(name?: string, username?: string): string {
    const source = name || username || 'U';
    const parts = source.trim().split(/\s+/);
    if (parts.length >= 2) {
      return (parts[0][0] + parts[1][0]).toUpperCase();
    }
    return source.slice(0, 2).toUpperCase();
  }

  getRelativeTime(timestampStr?: string): string {
    if (!timestampStr) return '';
    const date = new Date(timestampStr);
    const now = new Date();
    const diffMs = now.getTime() - date.getTime();
    if (isNaN(diffMs)) return '';

    const diffSec = Math.floor(diffMs / 1000);
    if (diffSec < 60) return 'just now';
    const diffMin = Math.floor(diffSec / 60);
    if (diffMin < 60) return `${diffMin}m ago`;
    const diffHours = Math.floor(diffMin / 60);
    if (diffHours < 24) return `${diffHours}h ago`;
    const diffDays = Math.floor(diffHours / 24);
    if (diffDays === 1) return 'yesterday';
    if (diffDays < 30) return `${diffDays}d ago`;
    const diffMonths = Math.floor(diffDays / 30);
    return `${diffMonths}mo ago`;
  }

  getActionIcon(action: string): string {
    const act = (action || '').toUpperCase();
    if (act.includes('REVERSE')) return 'undo';
    if (act.includes('DELETE')) return 'delete';
    if (act.includes('ADD') || act.includes('CREATE')) return 'add_circle';
    if (act.includes('EDIT') || act.includes('UPDATE')) return 'edit';
    if (act.includes('APPROVE')) return 'check_circle';
    if (act.includes('DISBURSE')) return 'payments';
    if (act.includes('LOGIN')) return 'login';
    if (act.includes('LOGOUT')) return 'logout';
    if (act.includes('PRINT')) return 'print';
    if (act.includes('EXPORT')) return 'file_download';
    if (act.includes('REJECT') || act.includes('FAILED')) return 'cancel';
    return 'info';
  }

  getActionClass(action: string): string {
    const act = (action || '').toUpperCase();
    if (act.includes('REVERSE')) return 'badge-reverse';
    if (act.includes('DELETE')) return 'badge-delete';
    if (act.includes('ADD') || act.includes('CREATE') || act.includes('LOGIN')) return 'badge-add';
    if (act.includes('EDIT') || act.includes('UPDATE')) return 'badge-edit';
    if (act.includes('APPROVE') || act.includes('DISBURSE')) return 'badge-approve';
    if (act.includes('PRINT') || act.includes('EXPORT')) return 'badge-print';
    if (act.includes('REJECT') || act.includes('FAILED')) return 'badge-reject';
    return 'badge-default';
  }

  isEdit(action?: string): boolean {
    const act = (action || '').toUpperCase();
    return act.includes('EDIT') || act.includes('UPDATE');
  }

  isReverse(action?: string): boolean {
    const act = (action || '').toUpperCase();
    return act.includes('REVERSE');
  }

  isAdd(action?: string): boolean {
    const act = (action || '').toUpperCase();
    return act.includes('ADD') || act.includes('CREATE');
  }

  isDelete(action?: string): boolean {
    const act = (action || '').toUpperCase();
    return act.includes('DELETE');
  }

  getFieldDiffs(oldJsonStr?: string, newJsonStr?: string): FieldDiffItem[] {
    const oldObj = this.parseJson(oldJsonStr) || {};
    const newObj = this.parseJson(newJsonStr) || {};

    const allKeys = Array.from(new Set([...Object.keys(oldObj), ...Object.keys(newObj)]));
    return allKeys.map((key) => {
      const oldV = oldObj[key];
      const newV = newObj[key];
      const type = this.determineValueType(newV !== undefined ? newV : oldV, key);
      const oldFormatted = this.formatValue(oldV, key);
      const newFormatted = this.formatValue(newV, key);
      const changed = JSON.stringify(oldV) !== JSON.stringify(newV);

      return {
        key,
        label: this.formatKeyLabel(key),
        oldVal: oldFormatted,
        newVal: newFormatted,
        rawOld: oldV,
        rawNew: newV,
        changed,
        type,
      };
    });
  }

  getFilteredFieldDiffs(oldJsonStr?: string, newJsonStr?: string): FieldDiffItem[] {
    let diffs = this.getFieldDiffs(oldJsonStr, newJsonStr);
    if (this.showOnlyModified) {
      const changedOnly = diffs.filter((d) => d.changed);
      diffs = changedOnly.length > 0 ? changedOnly : diffs;
    }
    if (this.propertySearchTerm.trim()) {
      const q = this.propertySearchTerm.trim().toLowerCase();
      diffs = diffs.filter(
        (d) =>
          d.key.toLowerCase().includes(q) ||
          d.label.toLowerCase().includes(q) ||
          d.oldVal.toLowerCase().includes(q) ||
          d.newVal.toLowerCase().includes(q)
      );
    }
    return diffs;
  }

  getChangedCount(oldJsonStr?: string, newJsonStr?: string): number {
    return this.getFieldDiffs(oldJsonStr, newJsonStr).filter((d) => d.changed).length;
  }

  getSeverityBadgeClass(severity?: string): string {
    const s = (severity || '').toUpperCase();
    if (s === 'CRITICAL') return 'bg-rose-100 text-rose-900 border border-rose-300 font-extrabold';
    if (s === 'WARNING') return 'bg-amber-100 text-amber-900 border border-amber-300 font-bold';
    return 'bg-blue-100 text-blue-900 border border-blue-300 font-medium';
  }

  getRiskLevelClass(riskLevel?: string): string {
    const r = (riskLevel || '').toUpperCase();
    if (r === 'HIGH' || r === 'CRITICAL') return 'bg-rose-100 text-rose-800 border border-rose-200';
    if (r === 'ELEVATED' || r === 'MEDIUM') return 'bg-amber-100 text-amber-800 border border-amber-200';
    return 'bg-emerald-100 text-emerald-800 border border-emerald-200';
  }
}
