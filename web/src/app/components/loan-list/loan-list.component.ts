import { Component, OnInit, AfterViewInit, ViewChild } from '@angular/core';
import { Store } from '@ngrx/store';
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
import { MatChipsModule } from '@angular/material/chips';
import { Router } from '@angular/router';

import { Loan, Member, SharedLoanType } from '@sacco/shared-models';
import { AppState } from '../../models/state.model';
import { loadLoans } from '../../state/loan/loans.actions';
import { selectAllLoans } from '../../state/loan/loans.selectors';
import { selectAllMembers } from '../../state/members/members.selectors';
import { selectAllLoanTypes } from '../../state/lookups/lookups.selectors';
import { map } from 'rxjs/operators';

@Component({
    selector: 'app-loan-list',
    standalone: true,
    imports: [
        CommonModule, FormsModule, MatFormFieldModule, MatInputModule, MatSelectModule,
        MatButtonModule,
        MatIconModule,
        MatTableModule,
        MatPaginatorModule,
        MatSortModule,
        MatChipsModule
    ],
    templateUrl: './loan-list.component.html',
  styleUrls: ['./loan-list.component.css']
})
export class LoanListComponent implements OnInit, AfterViewInit {
    loans$!: Observable<Loan[]>;
    members$!: Observable<Member[]>;

  
  // Filters
  searchText = '';
  presetId = 'all';
  presets = PERIOD_PRESETS;
  customStartDate = '';
  customEndDate = '';
  
  allLoans: Loan[] = [];
  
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

    const filtered = this.allLoans.filter(s => {
      const d = s.createdAt || 0;
      if (w.from != null && d < w.from) return false;
      if (w.to != null && d > w.to) return false;
      if (txt) {
        const str = `${s.status}`.toLowerCase();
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

  displayedColumns: string[] = ['date', 'member', 'amount', 'interest', 'disbursed', 'status', 'actions'];
    dataSource = new MatTableDataSource<Loan>();
    @ViewChild(MatPaginator) paginator!: MatPaginator;
    @ViewChild(MatSort) sort!: MatSort;

    constructor(
        private store: Store<AppState>,
        private router: Router
    ) { }

    ngOnInit(): void {
        this.store.dispatch(loadLoans());

        this.loans$ = this.store.select(selectAllLoans);
        this.members$ = this.store.select(selectAllMembers);

        this.loans$.subscribe(loans => {
            this.allLoans = loans ?? [];
            this.applyFilters();
        });
    }

    ngAfterViewInit(): void {
        this.dataSource.paginator = this.paginator;
        this.dataSource.sort = this.sort;
    }

    getMemberName(memberId: string): Observable<string> {
        return this.members$.pipe(
            map(members => members?.find(m => m.id === memberId)?.fullName || 'Unknown Member')
        );
    }

    viewDetails(loanId: string) {
        this.router.navigate(['/loans', loanId]);
    }
}
