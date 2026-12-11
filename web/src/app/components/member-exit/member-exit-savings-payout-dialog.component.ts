import { Component, Inject, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MAT_DIALOG_DATA, MatDialogRef, MatDialogModule } from '@angular/material/dialog';
import { MatButtonModule } from '@angular/material/button';
import { MatSelectModule } from '@angular/material/select';
import { MatInputModule } from '@angular/material/input';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { Store } from '@ngrx/store';
import { selectUser } from '../../state/auth/auth.selectors';
import { ApiService } from '../../services/api.service';
import { take } from 'rxjs';

@Component({
  selector: 'app-member-exit-savings-payout-dialog',
  standalone: true,
  imports: [MatSnackBarModule, CommonModule, ReactiveFormsModule, MatDialogModule, MatButtonModule, MatSelectModule, MatInputModule, MatFormFieldModule],
  template: `
    <h2 mat-dialog-title>Payout Member Savings</h2>
    <mat-dialog-content>
      <div class="mb-4 text-gray-600">
        Settle the savings payout for <strong class="text-gray-900">{{ data.memberName }}</strong>. 
        <span *ngIf="data.terminationFee > 0">A termination fee of <strong>{{ data.terminationFee | number:'1.2-2' }}</strong> is required.</span>
      </div>
      
      <div class="bg-gray-50 rounded-lg p-4 mb-6">
        <div>
          <div class="text-xs text-gray-500 uppercase tracking-wider font-semibold">Total Savings</div>
          <div class="text-xl font-bold text-emerald-600">{{ data.savingsAmount | number:'1.2-2' }}</div>
        </div>
      </div>

      <div class="bg-blue-50 border border-blue-100 rounded-lg p-4 mb-6">
        <div class="flex justify-between items-center">
          <div class="text-sm text-blue-900 font-semibold uppercase tracking-wider">Net Savings Payout</div>
          <div class="text-2xl font-bold text-blue-900">
            {{ netPayout | number:'1.2-2' }}
          </div>
        </div>
        <div class="text-xs text-gray-500 mt-1" *ngIf="form.get('feeSource')?.value === 'BANK'">
          (Fee paid separately by Bank/Cash. Full Savings will be paid out)
        </div>
      </div>

      <form [formGroup]="form" class="space-y-4">
        <div class="form-group" *ngIf="data.terminationFee > 0">
          <label class="block text-sm font-semibold text-gray-700 mb-1.5">How is the fee paid?</label>
          <select formControlName="feeSource" class="w-full px-4 py-2.5 border border-gray-200 rounded-lg focus:ring-2 focus:ring-emerald-500 outline-none bg-white">
            <option value="SAVING">Deduct from Savings</option>
            <option value="BANK">Paid separately via Bank/Cash</option>
          </select>
        </div>

        <div class="p-4 bg-gray-50 border border-gray-200 rounded-xl space-y-4" *ngIf="form.get('feeSource')?.value === 'SAVING' && data.terminationFee > 0">
          <div class="form-group">
            <label class="block text-sm font-semibold text-gray-700 mb-1.5">Deduct Fee From Saving Type</label>
            <select formControlName="deductFromSavingTypeId" class="w-full px-4 py-2.5 border border-gray-200 rounded-lg focus:ring-2 focus:ring-emerald-500 outline-none bg-white">
              <option value="">-- Select Saving Type --</option>
              <option *ngFor="let st of savingTypes" [value]="st.id">{{ st.name }}</option>
            </select>
          </div>
        </div>

        <div class="p-4 bg-gray-50 border border-gray-200 rounded-xl space-y-4" *ngIf="form.get('feeSource')?.value === 'BANK' && data.terminationFee > 0">
          <div class="form-group">
            <label class="block text-sm font-semibold text-gray-700 mb-1.5">Bank/Cash Account Receiving Fee</label>
            <select formControlName="feeBankAccountId" class="w-full px-4 py-2.5 border border-gray-200 rounded-lg focus:ring-2 focus:ring-emerald-500 outline-none bg-white">
              <option value="">-- Select Bank/Cash Account --</option>
              <option *ngFor="let acc of allBankCashAccounts" [value]="acc.id">{{ acc.name }}</option>
            </select>
          </div>
          <div class="form-group">
            <label class="block text-sm font-semibold text-gray-700 mb-1.5">Transaction Reference</label>
            <input type="text" formControlName="feeTransactionReference" class="w-full px-4 py-2.5 border border-gray-200 rounded-lg focus:ring-2 focus:ring-emerald-500 outline-none bg-white" placeholder="Txn Ref or Receipt No">
          </div>
        </div>

        <hr class="border-gray-200 my-6">

        <div class="form-group">
          <label class="block text-sm font-semibold text-gray-700 mb-1.5">Net Payout Method</label>
          <select formControlName="payoutMethod" class="w-full px-4 py-2.5 border border-gray-200 rounded-lg focus:ring-2 focus:ring-emerald-500 outline-none bg-white">
            <option value="BANK">Bank Transfer</option>
            <option value="CASH">Cash</option>
            <option value="TRANSFER">Internal Transfer (to another member)</option>
          </select>
        </div>

        <div class="p-4 bg-emerald-50 border border-emerald-100 rounded-xl space-y-4">
          <div class="form-group" *ngIf="form.get('payoutMethod')?.value === 'BANK'">
            <label class="block text-sm font-semibold text-gray-700 mb-1.5">Bank Account for Payout</label>
            <select formControlName="payoutAccountId" class="w-full px-4 py-2.5 border border-gray-200 rounded-lg focus:ring-2 focus:ring-emerald-500 outline-none bg-white">
              <option value="">-- Select Bank Account --</option>
              <option *ngFor="let acc of bankOnlyAccounts" [value]="acc.id">{{ acc.name }}</option>
            </select>
          </div>

          <div class="form-group" *ngIf="form.get('payoutMethod')?.value === 'CASH'">
            <label class="block text-sm font-semibold text-gray-700 mb-1.5">Cash Account for Payout</label>
            <select formControlName="payoutAccountId" class="w-full px-4 py-2.5 border border-gray-200 rounded-lg focus:ring-2 focus:ring-emerald-500 outline-none bg-white">
              <option value="">-- Select Cash Account --</option>
              <option *ngFor="let acc of cashOnlyAccounts" [value]="acc.id">{{ acc.name }}</option>
            </select>
          </div>

          <div class="form-group" *ngIf="form.get('payoutMethod')?.value === 'TRANSFER'">
            <label class="block text-sm font-semibold text-gray-700 mb-1.5">Target Member</label>
            <select formControlName="payoutTransferMemberId" class="w-full px-4 py-2.5 border border-gray-200 rounded-lg focus:ring-2 focus:ring-emerald-500 outline-none bg-white">
              <option value="">-- Select Target Member --</option>
              <option *ngFor="let m of members" [value]="m.id">{{ m.fullName }} ({{ m.idNumber || m.memberId }})</option>
            </select>
          </div>

          <div class="form-group" *ngIf="form.get('payoutMethod')?.value === 'TRANSFER'">
            <label class="block text-sm font-semibold text-gray-700 mb-1.5">Target Saving Type</label>
            <select formControlName="payoutTransferSavingTypeId" class="w-full px-4 py-2.5 border border-gray-200 rounded-lg focus:ring-2 focus:ring-emerald-500 outline-none bg-white">
              <option value="">-- Select Saving Type --</option>
              <option *ngFor="let st of savingTypes" [value]="st.id">{{ st.name }}</option>
            </select>
          </div>
        </div>
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancel</button>
      <button mat-flat-button color="primary" [disabled]="form.invalid || submitting" (click)="submit()">
        {{ submitting ? 'Processing...' : 'Settle Savings' }}
      </button>
    </mat-dialog-actions>
  `
})
export class MemberExitSavingsPayoutDialogComponent implements OnInit {
  private fb = inject(FormBuilder);
  private api = inject(ApiService);
  private snack = inject(MatSnackBar);
  private store = inject(Store);
  
  form: FormGroup;
  submitting = false;
  userId = '';

  allBankCashAccounts: any[] = [];
  bankOnlyAccounts: any[] = [];
  cashOnlyAccounts: any[] = [];
  savingTypes: any[] = [];
  members: any[] = [];

  constructor(
    @Inject(MAT_DIALOG_DATA) public data: any,
    private dialogRef: MatDialogRef<MemberExitSavingsPayoutDialogComponent>
  ) {
    this.form = this.fb.group({
      feeSource: ['SAVING', Validators.required],
      deductFromSavingTypeId: [''],
      feeBankAccountId: [''],
      feeTransactionReference: [''],
      payoutMethod: ['BANK', Validators.required],
      payoutAccountId: [''],
      payoutTransferMemberId: [''],
      payoutTransferSavingTypeId: ['']
    });

    this.store.select(selectUser).pipe(take(1)).subscribe(u => {
      if (u) this.userId = (u as any).id;
    });

    this.form.get('payoutMethod')?.valueChanges.subscribe(() => {
      this.form.get('payoutAccountId')?.setValue('');
      this.form.get('payoutTransferMemberId')?.setValue('');
      this.form.get('payoutTransferSavingTypeId')?.setValue('');
    });
  }

  get netPayout(): number {
    const total = this.data.savingsAmount;
    if (this.form.get('feeSource')?.value === 'SAVING' && this.data.terminationFee > 0) {
      return total - this.data.terminationFee;
    }
    return total;
  }

  ngOnInit() {
    this.api.getAccounts().subscribe({
      next: (accounts) => {
        const accs = accounts || [];
        this.allBankCashAccounts = accs.filter((a: any) => a.accountCategory === 1 || a.accountCategory === 2);
        this.bankOnlyAccounts = accs.filter((a: any) => a.accountCategory === 1 && a.isActive !== false);
        this.cashOnlyAccounts = accs.filter((a: any) => a.accountCategory === 2 && a.isActive !== false);
      },
      error: (err) => console.error('Failed to load accounts', err)
    });

    this.api.getSavingTypes().subscribe({
      next: (types) => this.savingTypes = types || [],
      error: (err) => console.error('Failed to load saving types', err)
    });

    this.api.getMembers().subscribe({
      next: (members) => this.members = (members || []).filter((m: any) => (m.status === 1 || m.status == null) && m.id !== this.data.memberId),
      error: (err) => console.error('Failed to load members', err)
    });
  }

  submit() {
    if (this.form.invalid) return;

    if (this.data.terminationFee > 0) {
      if (this.form.get('feeSource')?.value === 'SAVING' && !this.form.get('deductFromSavingTypeId')?.value) {
        this.snack.open('Please select the saving type to deduct the fee from', 'Close', { duration: 3000 });
        return;
      }
      if (this.form.get('feeSource')?.value === 'BANK') {
        if (!this.form.get('feeBankAccountId')?.value) {
          this.snack.open('Please select the account receiving the fee', 'Close', { duration: 3000 });
          return;
        }
      }
    }

    if (this.form.get('payoutMethod')?.value === 'TRANSFER') {
      if (!this.form.get('payoutTransferMemberId')?.value || !this.form.get('payoutTransferSavingTypeId')?.value) {
        this.snack.open('Please select both the target member and target saving type for the internal transfer', 'Close', { duration: 3000 });
        return;
      }
    } else {
      if (!this.form.get('payoutAccountId')?.value) {
        this.snack.open('Please select an account for the net payout', 'Close', { duration: 3000 });
        return;
      }
    }

    this.submitting = true;
    const payload = {
      ...this.form.value,
      payoutBy: this.userId
    };

    this.api.payoutSavingsMemberExit(this.data.id, payload).subscribe({
      next: () => {
        this.snack.open('Member savings paid out successfully.', 'Close', { duration: 5000 });
        this.dialogRef.close(true);
      },
      error: (err: any) => {
        this.snack.open(err.error?.message || 'Payout failed', 'Close', { duration: 5000 });
        this.submitting = false;
      }
    });
  }
}
