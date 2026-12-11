import { Component, OnInit, AfterViewInit, ViewChild, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { MatCardModule } from '@angular/material/card';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatTableDataSource, MatTableModule } from '@angular/material/table';
import { MatPaginator, MatPaginatorModule } from '@angular/material/paginator';
import { MatSort, MatSortModule } from '@angular/material/sort';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { ConfirmDialogComponent } from '../confirm-dialog/confirm-dialog.component';
import { MatTooltipModule } from '@angular/material/tooltip';
import { MatTabsModule } from '@angular/material/tabs';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Store } from '@ngrx/store';
import { combineLatest, Observable, map } from 'rxjs';
import { FormsModule } from '@angular/forms';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';

import { Withdrawal } from '@sacco/shared-models';
import { AppState } from '../../models/state.model';
import { deleteWithdrawal, loadWithdrawals, approveWithdrawal, rejectWithdrawal, disburseWithdrawal } from '../../state/withdrawals/withdrawals.actions';
import { selectAllWithdrawals } from '../../state/withdrawals/withdrawals.selectors';
import { selectAllMembers } from '../../state/members/members.selectors';
import { selectAllAccounts, selectAllSavingTypes } from '../../state/lookups/lookups.selectors';
import { selectPermissions } from '../../state/auth/auth.selectors';
import { WithdrawalFormComponent } from '../withdrawal-form/withdrawal-form.component';
import { WithdrawalDisburseDialogComponent } from '../withdrawal-disburse-dialog/withdrawal-disburse-dialog.component';
import { GenericDetailDialogComponent, DetailDialogData } from '../generic-detail-dialog/generic-detail-dialog.component';
import { SettingsService } from '../../services/settings.service';
import { VoucherService } from '../../services/voucher.service';
import { VoucherDialogComponent } from '../voucher-dialog/voucher-dialog.component';
import { PERIOD_PRESETS, periodWindow, PeriodWindow } from '../../utils/finance-format';

@Component({
  selector: 'app-withdrawal-list',
  standalone: true,
  imports: [
    CommonModule,
    MatButtonModule,
    MatIconModule,
    MatTableModule,
    MatPaginatorModule,
    MatSortModule,
    MatDialogModule,
    MatTooltipModule,
    MatTabsModule,
    FormsModule, MatFormFieldModule, MatInputModule, MatSelectModule
  ],
  templateUrl: './withdrawal-list.component.html',
  styleUrls: ['./withdrawal-list.component.css']
})
export class WithdrawalListComponent implements OnInit, AfterViewInit {
  displayedColumns: string[] = ['memberName', 'savingTypeName', 'amount', 'ftp', 'bankName', 'date', 'status', 'actions'];

  requestsDataSource = new MatTableDataSource<any>();
  approvedDataSource = new MatTableDataSource<any>();
  disbursedDataSource = new MatTableDataSource<any>();

  permissions$!: Observable<string[]>;

  @ViewChild('requestsPaginator') requestsPaginator!: MatPaginator;
  @ViewChild('requestsSort') requestsSort!: MatSort;

  @ViewChild('approvedPaginator') approvedPaginator!: MatPaginator;
  @ViewChild('approvedSort') approvedSort!: MatSort;

  @ViewChild('disbursedPaginator') disbursedPaginator!: MatPaginator;
  @ViewChild('disbursedSort') disbursedSort!: MatSort;

  // Filters
  searchText = '';
  presetId = 'all';
  presets = PERIOD_PRESETS;
  customStartDate = '';
  customEndDate = '';
  
  allData: any[] = [];

  constructor(private store: Store<AppState>, private dialog: MatDialog, private settingsService: SettingsService) {
    this.permissions$ = this.store.select(selectPermissions);
  }

  get requiresDisbursement(): boolean {
    return this.settingsService.get('withdrawal_requires_disbursement') === 'true';
  }

  ngOnInit(): void {
    this.store.dispatch(loadWithdrawals());

    combineLatest([
      this.store.select(selectAllWithdrawals),
      this.store.select(selectAllMembers),
      this.store.select(selectAllSavingTypes),
      this.store.select(selectAllAccounts),
    ]).pipe(
      map(([withdrawals, members, savingTypes, accounts]) =>
        (withdrawals ?? []).map(w => {
          const m = members?.find(x => x.id === w.memberId);
          return {
            ...w,
            memberNumber: m?.memberid || m?.idNumbe || '-',
            memberName: m?.fullName ?? 'Unknown',
            savingTypeName: savingTypes?.find(s => s.id === w.savingTypeId)?.name ?? 'Unknown',
            bankName: accounts?.find(a => a.id === w.bankId)?.name ?? 'Unknown',
          };
        })
      )
    ).subscribe(rows => {
      this.allData = rows;
      this.applyFilters();
    });
  }

  getFilterWindow(): PeriodWindow {
    if (this.presetId === 'custom') {
      const from = this.customStartDate ? new Date(this.customStartDate).getTime() : null;
      let to = this.customEndDate ? new Date(this.customEndDate).getTime() : null;
      if (to) {
        to = to + 24 * 60 * 60 * 1000 - 1; 
      }
      return { from, to };
    }
    return periodWindow(this.presetId);
  }

  applyFilters() {
    const w = this.getFilterWindow();
    const txt = this.searchText.toLowerCase().trim();

    const filtered = this.allData.filter(r => {
      const d = r.date || r.createdAt || 0;
      if (w.from != null && d < w.from) return false;
      if (w.to != null && d > w.to) return false;

      if (txt) {
        const str = `${r.memberName} ${r.memberNumber} ${r.savingTypeName} ${r.bankName} ${r.ftpRef || ''} ${r.status || ''}`.toLowerCase();
        if (!str.includes(txt)) return false;
      }
      return true;
    });

    this.requestsDataSource.data = filtered.filter(r => r.status === 'PENDING' || r.status === 'REJECTED');
    this.approvedDataSource.data = filtered.filter(r => r.status === 'APPROVED');
    this.disbursedDataSource.data = filtered.filter(r => r.status === 'DISBURSED' || r.status === 'POSTED' || !r.status);

    if (this.requestsPaginator) this.requestsDataSource.paginator = this.requestsPaginator;
    if (this.requestsSort) this.requestsDataSource.sort = this.requestsSort;

    if (this.approvedPaginator) this.approvedDataSource.paginator = this.approvedPaginator;
    if (this.approvedSort) this.approvedDataSource.sort = this.approvedSort;

    if (this.disbursedPaginator) this.disbursedDataSource.paginator = this.disbursedPaginator;
    if (this.disbursedSort) this.disbursedDataSource.sort = this.disbursedSort;
  }

  onFilterChange() {
    this.applyFilters();
  }

  ngAfterViewInit(): void {
    this.applyFilters();
  }

  onAdd() {
    this.dialog.open(WithdrawalFormComponent, { width: '90vw', maxWidth: '1000px' });
  }

  private voucherService = inject(VoucherService);
  private snackBar = inject(MatSnackBar);

  printVoucher(row: any) {
    if (!row.id) return;
    this.voucherService.generateVoucher(row.id, 'WITHDRAWAL').subscribe({
      next: (data: any) => {
        this.dialog.open(VoucherDialogComponent, {
          width: '800px',
          data: data,
          disableClose: false
        });
      },
      error: (err: any) => {
        this.snackBar.open('Failed to generate voucher: ' + (err.error?.message || err.message), 'Close', { duration: 3000 });
      }
    });
  }

  onView(row: any) {
    const dialogData: DetailDialogData = {
      title: 'Withdrawal Info',
      subTitle: row.memberName,
      icon: 'payments',
      data: row,
      fields: [
        { key: 'memberNumber', label: 'Member ID', type: 'text' },
        { key: 'memberName', label: 'Member Name', type: 'text' },
        { key: 'savingTypeName', label: 'Saving Type', type: 'text' },
        { key: 'amount', label: 'Amount', type: 'currency' },
        { key: 'ftp', label: 'FTP Ref', type: 'text' },
        { key: 'bankName', label: 'Credit Account', type: 'text' },
        { key: 'date', label: 'Date', type: 'date' },
        { key: 'status', label: 'Status', type: 'text' },
        { key: 'remark', label: 'Remark', type: 'text' },
        { key: 'disbursedAt', label: 'Disbursed At', type: 'date' },
        { key: 'disbursedReference', label: 'Disbursement Ref', type: 'text' },
      ]
    };
    this.dialog.open(GenericDetailDialogComponent, { data: dialogData });
  }

  onEdit(row: any) {
    this.dialog.open(WithdrawalFormComponent, { width: '90vw', maxWidth: '1000px', data: { withdrawal: row as Withdrawal } });
  }

  onDelete(row: any) {
    if (!row.id) return;
    {
      this.store.dispatch(deleteWithdrawal({ id: row.id }));
    }
  }

  onApprove(row: any) {
    if (row.id) {
      const dialogRef = this.dialog.open(ConfirmDialogComponent, { data: { title: 'Approve Withdrawal', message: `Approve this withdrawal of ${row.amount} ETB for ${row.memberName}?`, confirmText: 'Approve' } });
      dialogRef.afterClosed().subscribe(res => {
        if (res) {
          this.store.dispatch(approveWithdrawal({ id: row.id }));
        }
      });
    }
  }

  onDisburse(row: any) {
    if (!row.id) return;
    const dialogRef = this.dialog.open(WithdrawalDisburseDialogComponent, {
      width: '420px',
      data: { memberName: row.memberName, amount: row.amount }
    });
    dialogRef.afterClosed().subscribe(result => {
      if (result) {
        this.store.dispatch(disburseWithdrawal({ id: row.id, referenceNo: result.referenceNo }));
      }
    });
  }

  onReject(row: any) {
    if (row.id) {
      const dialogRef = this.dialog.open(ConfirmDialogComponent, { data: { title: 'Reject Withdrawal', message: `Reject this withdrawal of ${row.amount} ETB for ${row.memberName}?`, confirmText: 'Reject', isDanger: true } });
      dialogRef.afterClosed().subscribe(res => {
        if (res) {
          this.store.dispatch(rejectWithdrawal({ id: row.id }));
        }
      });
    }
  }

  onPrint(row: any) {
    this.printVoucher(row);
  }

  getStatusBadgeStyle(status?: string): Record<string, string> {
    switch (status ?? 'POSTED') {
      case 'PENDING':
        return { background: '#fef3c7', color: '#b45309' };
      case 'APPROVED':
        return { background: '#f5f3ff', color: '#6d28d9' };
      case 'REJECTED':
        return { background: '#fee2e2', color: '#b91c1c' };
      case 'DISBURSED':
        return { background: '#dcfce7', color: '#15803d' };
      default:
        return { background: '#d1fae5', color: '#047857' };
    }
  }
}
