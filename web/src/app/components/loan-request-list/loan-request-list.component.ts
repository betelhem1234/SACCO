import { Component, OnInit, AfterViewInit, ViewChild } from '@angular/core';
import { Store } from '@ngrx/store';
import { ConfirmDialogComponent } from '../confirm-dialog/confirm-dialog.component';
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
import { MatChipsModule } from '@angular/material/chips';

import { LoanRequest, Member, SharedLoanType } from '@sacco/shared-models';
import { AppState } from '../../models/state.model';
import { loadLoanRequests, approveLoanRequest } from '../../state/loan/loans.actions';
import { selectAllRequests } from '../../state/loan/loans.selectors';
import { selectAllMembers } from '../../state/members/members.selectors';
import { selectAllLoanTypes } from '../../state/lookups/lookups.selectors';
import { LoanRequestFormComponent } from '../loan-request-form/loan-request-form.component';
import { map } from 'rxjs/operators';
import { combineLatest } from 'rxjs';
import { GenericDetailDialogComponent, DetailDialogData } from '../generic-detail-dialog/generic-detail-dialog.component';

export interface EnrichedLoanRequest extends LoanRequest {
  memberName: string;
  loanTypeName: string;
}

@Component({
  selector: 'app-loan-request-list',
  standalone: true,
  imports: [
    CommonModule, FormsModule, MatFormFieldModule, MatInputModule, MatSelectModule,
    MatButtonModule,
    MatIconModule,
    MatTableModule,
    MatPaginatorModule,
    MatSortModule,
    MatDialogModule,
    MatChipsModule
  ],
  templateUrl: './loan-request-list.component.html',
  styleUrls: ['./loan-request-list.component.css']
})
export class LoanRequestListComponent implements OnInit, AfterViewInit {
  requests$!: Observable<EnrichedLoanRequest[]>;
  members$!: Observable<Member[]>;
  loanTypes$!: Observable<SharedLoanType[]>;


  // Filters
  searchText = '';
  presetId = 'all';
  presets = PERIOD_PRESETS;
  customStartDate = '';
  customEndDate = '';
  
  allRequests: EnrichedLoanRequest[] = [];
  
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

    const filtered = this.allRequests.filter(s => {
      const d = s.createdAt || 0;
      if (w.from != null && d < w.from) return false;
      if (w.to != null && d > w.to) return false;
      if (txt) {
        const str = `${s.memberName} ${s.status} ${s.loanTypeName} ${s.purpose || ''}`.toLowerCase();
        if (!str.includes(txt)) return false;
      }
      return true;
    });

    this.dataSource.data = filtered.sort((a, b) => (b.createdAt || 0) - (a.createdAt || 0));

    if (this.paginator) this.dataSource.paginator = this.paginator;
    if (this.sort) this.dataSource.sort = this.sort;
  }

  onFilterChange() {
    this.applyFilters();
  }

  displayedColumns: string[] = ['date', 'member', 'loanType', 'amount', 'months', 'status', 'actions'];
  dataSource = new MatTableDataSource<EnrichedLoanRequest>();
  @ViewChild(MatPaginator) paginator!: MatPaginator;
  @ViewChild(MatSort) sort!: MatSort;

  constructor(private store: Store<AppState>, private dialog: MatDialog) { }

  ngOnInit(): void {
    this.store.dispatch(loadLoanRequests());

    this.requests$ = combineLatest([
      this.store.select(selectAllRequests),
      this.store.select(selectAllMembers),
      this.store.select(selectAllLoanTypes)
    ]).pipe(
      map(([reqs, members, types]) => {
        return (reqs || []).map(r => ({
          ...r,
          memberName: members?.find(m => m.id === r.memberId)?.fullName || 'Unknown',
          loanTypeName: types?.find(t => t.id === r.loanTypeId)?.name || 'Unknown'
        }));
      })
    );

    this.requests$.subscribe(reqs => {
      // Sort by createdAt descending
      this.allRequests = reqs ?? [];
      this.applyFilters();
    });
  }

  ngAfterViewInit(): void {
    this.dataSource.paginator = this.paginator;
    this.dataSource.sort = this.sort;
  }

  onAdd() {
    this.dialog.open(LoanRequestFormComponent, { width: '90vw', maxWidth: '1000px' });
  }

  onView(row: EnrichedLoanRequest) {
    const dialogData: DetailDialogData = {
      title: 'Loan Request Details',
      subTitle: row.memberName,
      icon: 'request_quote',
      data: row,
      fields: [
        { key: 'memberName', label: 'Member Name', type: 'text' },
        { key: 'loanTypeName', label: 'Loan Type', type: 'text' },
        { key: 'requestedAmount', label: 'Amount', type: 'currency' },
        { key: 'requestedMonths', label: 'Term Length', type: 'custom', formatFn: (v) => `${v} months` },
        { key: 'status', label: 'Status', type: 'text' },
        { key: 'purpose', label: 'Purpose', type: 'text' },
        { key: 'createdAt', label: 'Applied At', type: 'date' },
        { key: 'approvedAt', label: 'Approved At', type: 'date' },
      ]
    };
    this.dialog.open(GenericDetailDialogComponent, { data: dialogData });
  }

  onApprove(requestId: string) {
    const dialogRef = this.dialog.open(ConfirmDialogComponent, { data: { title: 'Approve Loan', message: 'Approve this loan request?', confirmText: 'Approve' } });
    dialogRef.afterClosed().subscribe(res => {
      if (res) {
        this.store.dispatch(approveLoanRequest({ requestId, approvedBy: '00000000-0000-0000-0000-000000000001' }));
      }
    });
  }
}
