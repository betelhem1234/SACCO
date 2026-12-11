import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatTableModule } from '@angular/material/table';
import { MatTabsModule } from '@angular/material/tabs';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Store } from '@ngrx/store';
import { AppState } from '../../models/state.model';
import { Dividend, DividendDetail } from '@sacco/shared-models';
import {
  selectAllDividends, selectDividendDetail
} from '../../state/dividend/dividends.selectors';
import {
  loadDividends, deleteDividend, publishDividend, loadDividendDetail
} from '../../state/dividend/dividends.actions';
import { DividendGenerateDialogComponent } from './dividend-generate-dialog.component';
import { DividendDetailDialogComponent } from './dividend-detail-dialog.component';

@Component({
  selector: 'app-dividend',
  standalone: true,
  imports: [CommonModule, MatButtonModule, MatIconModule, MatTableModule, MatTabsModule, MatDialogModule, MatTooltipModule],
  templateUrl: './dividend.component.html',
  styleUrls: ['./dividend.component.css']
})
export class DividendComponent implements OnInit {
  dividends: Dividend[] = [];
  detail: DividendDetail | null = null;
  columns = ['period', 'netProfit', 'distribution', 'dividendSharePercentage', 'status', 'actions'];

  constructor(
    private dialog: MatDialog,
    private store: Store<AppState>
  ) {}

  ngOnInit() {
    this.store.dispatch(loadDividends());
    this.store.select(selectAllDividends).subscribe(list => this.dividends = list ?? []);
    this.store.select(selectDividendDetail).subscribe(d => this.detail = d);
  }

  onGenerate() {
    this.dialog.open(DividendGenerateDialogComponent, { width: '700px', maxWidth: '95vw' });
  }

  onView(row: Dividend) {
    if (!row.id) return;
    this.store.dispatch(loadDividendDetail({ id: row.id }));
    this.dialog.open(DividendDetailDialogComponent, { width: '840px', maxWidth: '95vw' });
  }

  onPublish(row: Dividend) {
    if (!row.id) return;
    {
      this.store.dispatch(publishDividend({ id: row.id }));
    }
  }

  onDelete(row: Dividend) {
    if (!row.id) return;
    {
      this.store.dispatch(deleteDividend({ id: row.id }));
    }
  }

  nz(n: number | undefined): number {
    return n ?? 0;
  }

  pctLabel(p: number | undefined): string {
    if (p == null) return '—';
    return (p * 100).toLocaleString(undefined, { maximumFractionDigits: 4 }) + '%';
  }

  fmt(n: number | undefined): string {
    return (n ?? 0).toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  }

  periodLabel(row: Dividend): string {
    const s = row.startDate ? new Date(row.startDate).toLocaleDateString() : '?';
    const e = row.endDate ? new Date(row.endDate).toLocaleDateString() : '?';
    return `${s} – ${e}`;
  }

  statusLabel(row: Dividend): string {
    if (row.isPublished) return 'PUBLISHED';
    if (row.isDistributed) return 'DISTRIBUTED';
    return 'NEW';
  }

  statusClass(row: Dividend): string {
    if (row.isPublished) return 'bg-emerald-100 text-emerald-800';
    if (row.isDistributed) return 'bg-amber-100 text-amber-800';
    return 'bg-gray-100 text-gray-700';
  }
}