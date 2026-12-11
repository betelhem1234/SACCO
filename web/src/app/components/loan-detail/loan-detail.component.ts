import { Component, OnInit, inject } from '@angular/core';
import { FormBuilder, FormGroup, Validators, ReactiveFormsModule } from '@angular/forms';
import { Store } from '@ngrx/store';
import { Observable, BehaviorSubject, combineLatest } from 'rxjs';
import { filter, map, switchMap, tap } from 'rxjs/operators';
import { CommonModule } from '@angular/common';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatCardModule } from '@angular/material/card';
import { MatTableDataSource, MatTableModule } from '@angular/material/table';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatChipsModule } from '@angular/material/chips';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatDialog } from '@angular/material/dialog';
import { ActivatedRoute, Router } from '@angular/router';
import { VoucherService } from '../../services/voucher.service';
import { VoucherDialogComponent } from '../voucher-dialog/voucher-dialog.component';

import { Loan, LoanSchedule, Member, Account, DisburseRequest, RepaymentRequest, DueAmountResponse } from '@sacco/shared-models';
import { AppState } from '../../models/state.model';
import { loadLoanSchedule, disburseLoan, repayLoan, reverseDisbursement, loadLoans } from '../../state/loan/loans.actions';
import { selectAllLoans, selectScheduleForLoan } from '../../state/loan/loans.selectors';
import { selectAllMembers } from '../../state/members/members.selectors';
import { selectAllAccounts } from '../../state/lookups/lookups.selectors';
import { ApiService } from '../../services/api.service';

@Component({
    selector: 'app-loan-detail',
    standalone: true,
    imports: [
        CommonModule,
        MatButtonModule,
        MatIconModule,
        MatTableModule,
        MatCardModule,
        MatFormFieldModule,
        MatInputModule,
        MatSelectModule,
        MatChipsModule,
        ReactiveFormsModule
    ],
    templateUrl: './loan-detail.component.html',
  styleUrls: ['./loan-detail.component.css']
})
export class LoanDetailComponent implements OnInit {
    loanId!: string;
    loan$!: Observable<Loan | undefined>;
    memberName$!: Observable<string>;
    totalDue$ = new BehaviorSubject<number | null>(null);
    dueDetails$ = new BehaviorSubject<DueAmountResponse | null>(null);
    isRecalculating = false;

    scheduleColumns = ['no', 'dueDate', 'monthlyPayment', 'principal', 'interest', 'interestOfInterest', 'penalty', 'total', 'paid', 'status'];
    scheduleDataSource = new MatTableDataSource<LoanSchedule>();

    accounts$!: Observable<Account[]>;

    disburseForm!: FormGroup;
    repayForm!: FormGroup;

    private voucherService = inject(VoucherService);
    private snackBar = inject(MatSnackBar);
    private dialog = inject(MatDialog);

    transactions$: Observable<any[]> | undefined;
    transactionColumns = ['date', 'type', 'amount', 'referenceNo', 'actions'];

    constructor(
        private route: ActivatedRoute,
        private router: Router,
        private store: Store<AppState>,
        private fb: FormBuilder,
        private apiService: ApiService
    ) { }

    ngOnInit() {
        this.loanId = this.route.snapshot.paramMap.get('id')!;

        // Dispatch to load schedule
        this.store.dispatch(loadLoanSchedule({ loanId: this.loanId }));

        // Get lookups for forms
        this.accounts$ = this.store.select(selectAllAccounts);

        // Initialise forms
        this.disburseForm = this.fb.group({
            cashAccountId: ['', Validators.required],
            referenceNo: [''],
            feeSource: ['FROM_DISBURSED_AMOUNT'],
            feeAccountId: ['']
        });

        this.repayForm = this.fb.group({
            amount: [null, [Validators.required, Validators.min(1)]],
            cashAccountId: ['', Validators.required],
            referenceNo: ['']
        });

        // Select Loan from store
        this.loan$ = this.store.select(selectAllLoans).pipe(
            map(loans => loans?.find(l => l.id === this.loanId))
        );

        // Select member name
        const members$ = this.store.select(selectAllMembers);
        this.memberName$ = combineLatest([this.loan$, members$]).pipe(
            map(([loan, members]) => {
                if (!loan || !members) return 'Unknown Member';
                const m = members.find(m => m.id === loan.memberId);
                return m ? m.fullName : 'Unknown Member';
            })
        );

        // Subscribe to Schedule
        this.store.select(selectScheduleForLoan(this.loanId)).subscribe(schedule => {
            // Sort by installment number
            this.scheduleDataSource.data = [...(schedule ?? [])].sort((a, b) => a.installmentNo - b.installmentNo);
        });

        // Fetch dynamic total due and breakdown
        this.fetchDue();
        this.fetchTransactions();
    }

    fetchTransactions() {
        this.transactions$ = this.apiService.getLoanTransactions(this.loanId);
    }

    fetchDue() {
        this.apiService.getLoanDue(this.loanId).subscribe({
            next: (res) => {
                this.totalDue$.next(res.totalDue);
                this.dueDetails$.next(res);
            },
            error: () => {
                this.totalDue$.next(0);
                this.dueDetails$.next(null);
            }
        });
    }

    onRecalculatePenalty() {
        this.isRecalculating = true;
        this.apiService.recalculateLoanPenalty(this.loanId).subscribe({
            next: (schedules) => {
                this.isRecalculating = false;
                this.scheduleDataSource.data = [...(schedules ?? [])].sort((a, b) => a.installmentNo - b.installmentNo);
                this.fetchDue();
            },
            error: () => {
                this.isRecalculating = false;
            }
        });
    }

    fillTotalDue(amount: number | null | undefined) {
        if (amount && amount > 0) {
            this.repayForm.patchValue({ amount });
        }
    }

    goBack() {
        this.router.navigate(['/loans']);
    }

    onDisburse(loanId: string) {
        if (this.disburseForm.invalid) return;
        const req: DisburseRequest = this.disburseForm.value;
        // Dispatch
        this.store.dispatch(disburseLoan({ loanId, payload: req }));
        // Also re-fetch the due amount after disbursement
        setTimeout(() => {
            this.fetchDue();
        }, 1000);
    }

    onRepay(loanId: string) {
        if (this.repayForm.invalid) return;
        const req: RepaymentRequest = this.repayForm.value;
        // Dispatch
        this.store.dispatch(repayLoan({ loanId, payload: req }));
        // Reset form amount
        this.repayForm.patchValue({ amount: null });
        // Re-fetch the due amount, schedule, and transactions
        setTimeout(() => {
            this.fetchDue();
            this.fetchTransactions();
            this.store.dispatch(loadLoanSchedule({ loanId }));
        }, 1000);
    }

    onReverseDisbursement(loanId: string) {
        const reason = window.prompt('Are you sure you want to reverse disbursement for this loan? Enter an optional reason/note:');
        if (reason === null) return; // User cancelled
        this.store.dispatch(reverseDisbursement({ loanId, reason: reason || undefined }));
        setTimeout(() => {
            this.store.dispatch(loadLoans());
            this.store.dispatch(loadLoanSchedule({ loanId }));
            this.fetchDue();
        }, 1000);
    }

    printVoucher(row: any) {
        if (!row.id) return;
        this.voucherService.generateVoucher(row.id, 'LOAN_TRANSACTION').subscribe({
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
}
