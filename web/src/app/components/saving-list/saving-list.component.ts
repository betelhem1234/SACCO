import { Component, OnInit, AfterViewInit, ViewChild } from '@angular/core';
import { Store } from '@ngrx/store';
import { ConfirmDialogComponent } from '../confirm-dialog/confirm-dialog.component';
import { VoucherService } from '../../services/voucher.service';
import { VoucherDialogComponent } from '../voucher-dialog/voucher-dialog.component';
import { Observable } from 'rxjs';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { PERIOD_PRESETS, periodWindow, PeriodWindow } from '../../utils/finance-format';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatTableDataSource, MatTableModule } from '@angular/material/table';
import { MatPaginator, MatPaginatorModule } from '@angular/material/paginator';
import { MatSort, MatSortModule } from '@angular/material/sort';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { MatTooltipModule } from '@angular/material/tooltip';
import { MatTabsModule } from '@angular/material/tabs';

import { Saving, Member, SavingType } from '@sacco/shared-models';
import { AppState } from '../../models/state.model';
import { deleteSaving, approveSaving, rejectSaving, reverseSaving } from '../../state/savings/savings.actions';
import { selectAllSavings } from '../../state/savings/savings.selectors';
import { selectAllMembers } from '../../state/members/members.selectors';
import { selectAllAccounts, selectAllSavingTypes } from '../../state/lookups/lookups.selectors';
import { combineLatest, map } from 'rxjs';
import { SavingFormComponent } from '../saving-form/saving-form.component';
import { GenericDetailDialogComponent, DetailDialogData } from '../generic-detail-dialog/generic-detail-dialog.component';

interface EnrichedSaving extends Saving {
  /** Human-readable member id (e.g. M-001) from Member.idNumbe */
  memberNumber: string;
  memberName: string;
  savingTypeName: string;
  accountDisplayName: string;
}

@Component({
  selector: 'app-saving-list',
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
    MatTabsModule
  ],
  templateUrl: './saving-list.component.html',
  styleUrls: ['./saving-list.component.css']
})
export class SavingListComponent implements OnInit, AfterViewInit {
  savings$!: Observable<EnrichedSaving[]>;

  // Filters
  searchText = '';
  presetId = 'all';
  presets = PERIOD_PRESETS;
  customStartDate = '';
  customEndDate = '';
  
  allData: EnrichedSaving[] = [];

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

    const filtered = this.allData.filter(s => {
      const d = s.savingDate || s.createdAt || 0;
      if (w.from != null && d < w.from) return false;
      if (w.to != null && d > w.to) return false;
      if (txt) {
        const str = `${s.memberName} ${s.memberNumber} ${s.savingTypeName} ${s.ftp || ''} ${s.status}`.toLowerCase();
        if (!str.includes(txt)) return false;
      }
      return true;
    });

    const requests = filtered.filter(s => s.status === 'PENDING' || s.status === 'REJECTED');
    const posted = filtered.filter(s => s.status === 'POSTED');
    
    this.requestsDataSource.data = requests;
    this.postedDataSource.data = posted;

    if (!this.requestsDataSource.paginator && this.requestsPaginator) this.requestsDataSource.paginator = this.requestsPaginator;
    if (!this.requestsDataSource.sort && this.requestsSort) this.requestsDataSource.sort = this.requestsSort;
    if (!this.postedDataSource.paginator && this.postedPaginator) this.postedDataSource.paginator = this.postedPaginator;
    if (!this.postedDataSource.sort && this.postedSort) this.postedDataSource.sort = this.postedSort;
  }

  onFilterChange() {
    this.applyFilters();
  }

  displayedColumns: string[] = ['memberId', 'memberName', 'savingType', 'accountName', 'amount', 'ftp', 'date', 'status', 'actions'];
  requestsDataSource = new MatTableDataSource<EnrichedSaving>();
  postedDataSource = new MatTableDataSource<EnrichedSaving>();
  @ViewChild('requestsPaginator', { static: false }) requestsPaginator!: MatPaginator;
  @ViewChild('postedPaginator', { static: false }) postedPaginator!: MatPaginator;
  @ViewChild('requestsSort', { static: false }) requestsSort!: MatSort;
  @ViewChild('postedSort', { static: false }) postedSort!: MatSort;

  constructor(private store: Store<AppState>, private dialog: MatDialog, private voucherService: VoucherService) { }

  ngOnInit(): void {
    const rawSavings$ = this.store.select(selectAllSavings);
    const members$ = this.store.select(selectAllMembers);
    const savingTypes$ = this.store.select(selectAllSavingTypes);
    const accounts$ = this.store.select(selectAllAccounts);

    this.savings$ = combineLatest([rawSavings$, members$, savingTypes$, accounts$]).pipe(
      map(([savings, members, types, accounts]) => {
        return (savings || []).map(saving => {
          const member = members?.find(m => m.id === saving.memberId);
          const type = types?.find(t => t.id === saving.savingType);
          const account = accounts?.find(a => a.id === saving.accountId);
          const accountDisplayName = account
            ? `${account.name}${account.accountNumber ? ' · ' + account.accountNumber : ''}`
            : 'Unknown account';
          return {
            ...saving,
            memberNumber: member?.idNumbe || member?.memberid || '—',
            memberName: member ? member.fullName : 'Unknown Member',
            savingTypeName: type ? type.name : 'Unknown Type',
            accountDisplayName
          };
        });
      })
    );

    this.savings$.subscribe(savings => {
      const requests = (savings || []).filter(s => s.status === 'PENDING' || s.status === 'REJECTED');
      const posted = (savings || []).filter(s => this.isPosted(s.status));
      this.requestsDataSource.data = requests;
      this.postedDataSource.data = posted;
      this.requestsDataSource.paginator = this.requestsPaginator;
      this.requestsDataSource.sort = this.requestsSort;
      this.postedDataSource.paginator = this.postedPaginator;
      this.postedDataSource.sort = this.postedSort;
    });
  }

  ngAfterViewInit(): void {
    this.requestsDataSource.paginator = this.requestsPaginator;
    this.requestsDataSource.sort = this.requestsSort;
    this.postedDataSource.paginator = this.postedPaginator;
    this.postedDataSource.sort = this.postedSort;
  }

  getTypeBadgeStyle(typeId: string): Record<string, string> {
    return { background: '#dbeafe', color: '#1d4ed8' };
  }

  getStatusBadgeStyle(status?: string): Record<string, string> {
    switch (status ?? 'POSTED') {
      case 'PENDING':
        return { background: '#fef3c7', color: '#b45309' };
      case 'REJECTED':
        return { background: '#fee2e2', color: '#b91c1c' };
      default:
        return { background: '#d1fae5', color: '#047857' };
    }
  }

  isPosted(status?: string): boolean {
    return !status || status === 'POSTED';
  }

  onApprove(row: EnrichedSaving) {
    if (row.id) {
      const dialogRef = this.dialog.open(ConfirmDialogComponent, { data: { title: 'Approve Saving', message: `Approve this saving for ${row.memberName} and post to ledger?`, confirmText: 'Approve' } });
      dialogRef.afterClosed().subscribe(res => {
        if (res) {
          this.store.dispatch(approveSaving({ id: row.id! }));
        }
      });
    }
  }

  onReject(row: EnrichedSaving) {
    if (row.id) {
      const dialogRef = this.dialog.open(ConfirmDialogComponent, { data: { title: 'Reject Saving', message: `Reject this saving for ${row.memberName}?`, confirmText: 'Reject', isDanger: true } });
      dialogRef.afterClosed().subscribe(res => {
        if (res) {
          this.store.dispatch(rejectSaving({ id: row.id! }));
        }
      });
    }
  }

  onReverse(row: EnrichedSaving) {
    if (row.id) {
      const dialogRef = this.dialog.open(ConfirmDialogComponent, { data: { title: 'Reverse Saving', message: `Reverse this saving for ${row.memberName} back to pending?`, confirmText: 'Reverse', isDanger: true } });
      dialogRef.afterClosed().subscribe(res => {
        if (res) {
          this.store.dispatch(reverseSaving({ id: row.id! }));
        }
      });
    }
  }

  onAdd() {
    this.dialog.open(SavingFormComponent, { width: '90vw', maxWidth: '1000px' });
  }

  onView(row: EnrichedSaving) {
    const dialogData: DetailDialogData = {
      title: 'Saving Details',
      subTitle: row.memberName,
      icon: 'savings',
      data: row,
      fields: [
        { key: 'memberNumber', label: 'Member ID', type: 'text' },
        { key: 'memberName', label: 'Member Name', type: 'text' },
        { key: 'savingTypeName', label: 'Saving Type', type: 'text' },
        { key: 'accountDisplayName', label: 'Account', type: 'text' },
        { key: 'savingAmount', label: 'Amount', type: 'currency' },
        { key: 'ftp', label: 'FTP Ref', type: 'text' },
        { key: 'savingDate', label: 'Date', type: 'date' },
        { key: 'status', label: 'Status', type: 'text' },
        { key: 'remark', label: 'Remark', type: 'text' },
        { key: 'createdAt', label: 'Recorded At', type: 'date' },
      ]
    };
    this.dialog.open(GenericDetailDialogComponent, { data: dialogData });
  }

  onEdit(row: EnrichedSaving) {
    const saving: Saving = {
      id: row.id!,
      memberId: row.memberId,
      savingAmount: row.savingAmount,
      savingDate: row.savingDate,
      ftp: row.ftp,
      savingType: row.savingType,
      accountId: row.accountId,
      remark: row.remark,
      createdAt: row.createdAt,
      status: row.status,
    };
    this.dialog.open(SavingFormComponent, { width: '90vw', maxWidth: '1000px', data: { saving } });
  }
  onPrint(saving: EnrichedSaving) {
    if (!saving.id) return;
    this.voucherService.generateVoucher(saving.id, 'SAVING').subscribe({
      next: (voucher: any) => {
        this.dialog.open(VoucherDialogComponent, {
          data: voucher,
          width: '800px'
        });
      },
      error: (err: any) => console.error('Failed to load voucher', err)
    });
  }

  onDelete(id: string) {
    const dialogRef = this.dialog.open(ConfirmDialogComponent, { data: { title: 'Delete Record', message: 'Are you sure you want to delete this record?', confirmText: 'Delete', isDanger: true } });
    dialogRef.afterClosed().subscribe(res => {
      if (res) {
        this.store.dispatch(deleteSaving({ id }));
      }
    });
  }
}
