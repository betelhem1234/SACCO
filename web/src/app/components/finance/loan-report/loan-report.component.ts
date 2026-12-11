import { Component, OnInit, inject } from '@angular/core';
import { CommonModule, DecimalPipe } from '@angular/common';
import { MatTabsModule } from '@angular/material/tabs';
import { MatCardModule } from '@angular/material/card';
import { MatTableModule } from '@angular/material/table';
import { MatIconModule } from '@angular/material/icon';
import { MatButtonModule } from '@angular/material/button';
import { ApiService } from '../../../services/api.service';
import { FilterBarComponent, FilterPeriod } from '../../filter-bar/filter-bar.component';
import { BehaviorSubject, combineLatest, Observable } from 'rxjs';
import { switchMap } from 'rxjs/operators';

@Component({
  selector: 'app-loan-report',
  standalone: true,
  imports: [CommonModule, MatTabsModule, MatCardModule, MatTableModule, MatIconModule, MatButtonModule, FilterBarComponent],
  providers: [DecimalPipe],
  templateUrl: './loan-report.component.html',
  styleUrls: ['./loan-report.component.css']
})
export class LoanReportComponent implements OnInit {
  private api = inject(ApiService);

  selectedTabIndex = 0;
  
  // Filters
  filterParams$ = new BehaviorSubject<any>({});
  
  // Data streams
  kpiData$!: Observable<any>;
  portfolioData$!: Observable<any[]>;
  disbursementData$!: Observable<any[]>;
  collectionData$!: Observable<any[]>;
  arrearsData$!: Observable<any[]>;
  agingData$!: Observable<any[]>;
  productData$!: Observable<any[]>;
  movementData$!: Observable<any[]>;
  writeOffData$!: Observable<any[]>;

  portfolioColumns = ['loanId', 'memberName', 'loanType', 'disbursedAmount', 'principalRepaid', 'principalOutstanding', 'interestOutstanding', 'status'];
  disbursementColumns = ['loanType', 'numberOfLoans', 'amountApproved', 'amountDisbursed'];
  collectionColumns = ['loanType', 'amountDue', 'principalCollected', 'interestCollected', 'totalCollected', 'collectionRate'];
  arrearsColumns = ['memberName', 'loanId', 'outstandingPrincipal', 'amountOverdue', 'daysOverdue', 'arrearsCategory', 'recoveryAction'];
  agingColumns = ['agingCategory', 'numberOfLoans', 'outstandingBalance', 'portfolioPercentage', 'provisionRate', 'requiredProvision'];
  productColumns = ['loanType', 'noOutstanding', 'totalOutstanding', 'portfolioPercentage', 'arrearsAmount', 'arrearsPercentage'];
  movementColumns = ['description', 'amount'];
  writeOffColumns = ['loanId', 'memberName', 'outstandingBalance', 'amountRecovered', 'amountWrittenOff', 'reason'];

  ngOnInit() {
    this.kpiData$ = this.filterParams$.pipe(switchMap(p => this.api.getLoanDashboardKpi(p)));
    this.portfolioData$ = this.filterParams$.pipe(switchMap(p => this.api.getLoanPortfolioReport(p)));
    this.disbursementData$ = this.filterParams$.pipe(switchMap(p => this.api.getLoanDisbursementReport(p)));
    this.collectionData$ = this.filterParams$.pipe(switchMap(p => this.api.getLoanCollectionReport(p)));
    this.arrearsData$ = this.filterParams$.pipe(switchMap(p => this.api.getLoanArrearsReport(p)));
    this.agingData$ = this.filterParams$.pipe(switchMap(p => this.api.getLoanAgingReport(p)));
    this.productData$ = this.filterParams$.pipe(switchMap(p => this.api.getLoanProductPerformanceReport(p)));
    this.movementData$ = this.filterParams$.pipe(switchMap(p => this.api.getLoanMovementReport(p)));
    this.writeOffData$ = this.filterParams$.pipe(switchMap(p => this.api.getLoanWriteOffReport(p)));
  }

  onFilterChanged(filter: { period: FilterPeriod, customStart?: string, customEnd?: string, searchText: string, status: string }) {
    const params: any = {};
    if (filter.customStart) params.startDate = new Date(filter.customStart).getTime();
    if (filter.customEnd) params.endDate = new Date(filter.customEnd).getTime();
    this.filterParams$.next(params);
  }

  onTabChange(event: any) {
    this.selectedTabIndex = event.index;
  }
}
