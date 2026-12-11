import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatTableModule } from '@angular/material/table';
import { MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { Store } from '@ngrx/store';
import { AppState } from '../../models/state.model';
import { selectDividendDetail } from '../../state/dividend/dividends.selectors';
import { DividendDetail } from '@sacco/shared-models';

@Component({
  selector: 'app-dividend-detail-dialog',
  standalone: true,
  imports: [CommonModule, MatButtonModule, MatIconModule, MatTableModule, MatDialogModule],
  templateUrl: './dividend-detail-dialog.component.html'
})
export class DividendDetailDialogComponent implements OnInit {
  private store = inject(Store<AppState>);
  private dialogRef = inject(MatDialogRef<DividendDetailDialogComponent>);

  detail: DividendDetail | null = null;
  columns = ['memberName', 'claimType', 'noOfDays', 'weighted', 'unit', 'amount'];

  ngOnInit() {
    this.store.select(selectDividendDetail).subscribe(d => this.detail = d);
  }

  fmt(n: number | null | undefined): string {
    return (n ?? 0).toLocaleString(undefined, { maximumFractionDigits: 2 });
  }

  fmtW(n: number | null | undefined): string {
    return (n ?? 0).toLocaleString(undefined, { maximumFractionDigits: 8 });
  }

  claimLabel(code: number | undefined): string {
    switch (code) {
      case 0: return 'Purchase';
      case 1: return 'Transfer in';
      case -1: return 'Transfer out';
      default: return '—';
    }
  }

  claimColor(code: number | undefined): string {
    switch (code) {
      case 0: return 'bg-blue-100 text-blue-800';
      case 1: return 'bg-emerald-100 text-emerald-800';
      case -1: return 'bg-rose-100 text-rose-800';
      default: return 'bg-gray-100 text-gray-700';
    }
  }

  periodLabel(): string {
    const d = this.detail?.dividend;
    if (!d) return '';
    const s = d.startDate ? new Date(d.startDate).toLocaleDateString() : '?';
    const e = d.endDate ? new Date(d.endDate).toLocaleDateString() : '?';
    return `${s} – ${e}`;
  }

  payoutPercent(): string {
    const p = this.detail?.dividend?.dividendSharePercentage;
    if (p == null) return '—';
    return (p * 100).toLocaleString(undefined, { maximumFractionDigits: 4 }) + '% of share value';
  }

  onClose() {
    this.dialogRef.close();
  }
}