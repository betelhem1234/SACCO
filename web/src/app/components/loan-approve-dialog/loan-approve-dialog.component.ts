import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialogRef, MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatRadioModule } from '@angular/material/radio';
import { MatTooltipModule } from '@angular/material/tooltip';
import { ApiService } from '../../services/api.service';
import { Account, LoanApprovalRequest, LoanRequest, Saving, SavingType } from '@sacco/shared-models';
import { combineLatest } from 'rxjs';

export interface LoanApproveDialogData {
  request: LoanRequest;
  memberName?: string;
  memberPhone?: string;
  loanTypeName?: string;
}

export interface MemberSavingTypeBalance {
  id: string;
  name: string;
  isMandatory: boolean;
  balance: number;
}

@Component({
  selector: 'app-loan-approve-dialog',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    MatButtonModule,
    MatDialogModule,
    MatIconModule,
    MatInputModule,
    MatSelectModule,
    MatRadioModule,
    MatTooltipModule
  ],
  templateUrl: './loan-approve-dialog.component.html',
  styleUrls: ['./loan-approve-dialog.component.css']
})
export class LoanApproveDialogComponent implements OnInit {
  private fb = inject(FormBuilder);
  private api = inject(ApiService);
  public dialogRef = inject(MatDialogRef<LoanApproveDialogComponent>);
  public data: LoanApproveDialogData = inject(MAT_DIALOG_DATA);

  form!: FormGroup;
  settings: Record<string, string> = {};
  bankAccounts: Account[] = [];
  savingBalances: MemberSavingTypeBalance[] = [];
  memberTotalSavings = 0;
  isLoading = true;

  // Fee Calculation States
  feeDeductionMode: 'ON_APPROVAL' | 'ON_DISBURSEMENT' = 'ON_DISBURSEMENT';
  serviceFee = 0;
  insuranceFee = 0;
  totalFees = 0;
  netPayout = 0;

  // Fee calculation explanations
  serviceFeeLabel = '';
  insuranceFeeLabel = '';

  ngOnInit(): void {
    const requested = Number(this.data.request.requestedAmount) || 0;
    const initialApproved = Number(this.data.request.approvedAmount) || requested;

    this.form = this.fb.group({
      approvedAmount: [initialApproved, [Validators.required, Validators.min(1), Validators.max(requested)]],
      serviceFeeSource: ['FROM_SAVING', Validators.required],
      serviceFeeSavingTypeId: [''],
      serviceFeeAccountId: [''],
      serviceFeeReferenceNo: [''],
      insuranceFeeSource: ['FROM_SAVING', Validators.required],
      insuranceFeeSavingTypeId: [''],
      insuranceFeeAccountId: [''],
      insuranceFeeReferenceNo: ['']
    });

    this.form.get('approvedAmount')?.valueChanges.subscribe(() => {
      this.calculateFees();
    });

    this.loadData();
  }

  loadData(): void {
    this.isLoading = true;

    // Load Settings
    this.api.getSettings().subscribe({
      next: (settings) => {
        this.settings = settings || {};
        const mode = this.settings['loan_fee_deduction_mode'] || 'ON_DISBURSEMENT';
        this.feeDeductionMode = mode.toUpperCase() === 'ON_APPROVAL' ? 'ON_APPROVAL' : 'ON_DISBURSEMENT';
        this.calculateFees();
        this.isLoading = false;
      },
      error: () => {
        this.feeDeductionMode = 'ON_DISBURSEMENT';
        this.calculateFees();
        this.isLoading = false;
      }
    });

    // Load Bank/Cash Accounts
    this.api.getAccounts().subscribe({
      next: (accounts) => {
        this.bankAccounts = (accounts || []).filter(
          a => (a.accountCategory === 1 || a.accountCategory === 2 || a.accountType === 1) && a.isActive !== false
        );
      },
      error: (err) => console.error('Failed to load accounts for loan approval', err)
    });

    // Load Saving Types and Member Savings to compute balance per saving type
    combineLatest([
      this.api.getSavingTypes(),
      this.api.getSavings()
    ]).subscribe({
      next: ([types, savings]) => {
        const savingTypes = types || [];
        const memberSavings = (savings || []).filter(
          s => s.memberId === this.data.request.memberId && (s.status === 'POSTED' || !s.status)
        );

        this.memberTotalSavings = memberSavings.reduce((sum, s) => sum + (Number(s.savingAmount) || 0), 0);

        this.savingBalances = savingTypes.map(st => {
          const bal = memberSavings
            .filter(s => s.savingType === st.id)
            .reduce((sum, s) => sum + (Number(s.savingAmount) || 0), 0);
          return {
            id: st.id || '',
            name: st.name,
            isMandatory: !!st.isMandatory,
            balance: Math.round(bal * 100) / 100
          };
        });

        // Default selected saving types: pick one with highest balance or first available
        const sorted = [...this.savingBalances].sort((a, b) => b.balance - a.balance);
        const bestCandidate = sorted.find(s => s.balance > 0) || this.savingBalances[0];

        if (bestCandidate) {
          if (!this.form.get('serviceFeeSavingTypeId')?.value) {
            this.form.patchValue({ serviceFeeSavingTypeId: bestCandidate.id });
          }
          if (!this.form.get('insuranceFeeSavingTypeId')?.value) {
            this.form.patchValue({ insuranceFeeSavingTypeId: bestCandidate.id });
          }
        }
      },
      error: (err) => console.error('Failed to load saving types and member savings', err)
    });
  }

  calculateFees(): void {
    const principal = Number(this.form?.get('approvedAmount')?.value) || 0;

    // Service fee calculation
    const srvType = this.settings['loan_service_fee_type'] || 'PERCENTAGE';
    const srvRate = Number(this.settings['loan_service_fee_rate']) || 0;
    if (srvRate <= 0) {
      this.serviceFee = 0;
      this.serviceFeeLabel = 'No service fee configured';
    } else if (srvType === 'FLAT' || srvType === 'FIXED') {
      this.serviceFee = srvRate;
      this.serviceFeeLabel = `Fixed fee: ${srvRate.toLocaleString()} ETB`;
    } else {
      this.serviceFee = Math.round((principal * srvRate / 100) * 100) / 100;
      this.serviceFeeLabel = `${srvRate}% of approved amount`;
    }

    // Insurance fee calculation
    const insType = this.settings['loan_insurance_fee_type'] || 'PERCENTAGE';
    const insRate = Number(this.settings['loan_insurance_fee_rate']) || 0;
    if (insRate <= 0) {
      this.insuranceFee = 0;
      this.insuranceFeeLabel = 'No insurance fee configured';
    } else if (insType === 'FLAT' || insType === 'FIXED') {
      this.insuranceFee = insRate;
      this.insuranceFeeLabel = `Fixed fee: ${insRate.toLocaleString()} ETB`;
    } else {
      this.insuranceFee = Math.round((principal * insRate / 100) * 100) / 100;
      this.insuranceFeeLabel = `${insRate}% of approved amount`;
    }

    this.totalFees = Math.round((this.serviceFee + this.insuranceFee) * 100) / 100;
    this.netPayout = Math.max(0, Math.round((principal - this.totalFees) * 100) / 100);
  }

  getSavingTypeBalance(typeId: string): number {
    const item = this.savingBalances.find(b => b.id === typeId);
    return item ? item.balance : 0;
  }

  getSavingTypeName(typeId: string): string {
    const item = this.savingBalances.find(b => b.id === typeId);
    return item ? item.name : 'Saving Account';
  }

  get serviceFeeSavingBalance(): number {
    return this.getSavingTypeBalance(this.form?.get('serviceFeeSavingTypeId')?.value);
  }

  get insuranceFeeSavingBalance(): number {
    return this.getSavingTypeBalance(this.form?.get('insuranceFeeSavingTypeId')?.value);
  }

  get hasInsufficientSavingsForServiceFee(): boolean {
    if (this.feeDeductionMode !== 'ON_APPROVAL' || this.serviceFee <= 0) return false;
    if (this.form.get('serviceFeeSource')?.value !== 'FROM_SAVING') return false;

    const srvTypeId = this.form.get('serviceFeeSavingTypeId')?.value;
    const insTypeId = this.form.get('insuranceFeeSavingTypeId')?.value;
    const insFromSaving = this.insuranceFee > 0 && this.form.get('insuranceFeeSource')?.value === 'FROM_SAVING';

    const bal = this.getSavingTypeBalance(srvTypeId);
    const needed = (insFromSaving && srvTypeId === insTypeId) ? (this.serviceFee + this.insuranceFee) : this.serviceFee;
    return needed > bal;
  }

  get hasInsufficientSavingsForInsuranceFee(): boolean {
    if (this.feeDeductionMode !== 'ON_APPROVAL' || this.insuranceFee <= 0) return false;
    if (this.form.get('insuranceFeeSource')?.value !== 'FROM_SAVING') return false;

    const srvTypeId = this.form.get('serviceFeeSavingTypeId')?.value;
    const insTypeId = this.form.get('insuranceFeeSavingTypeId')?.value;
    const srvFromSaving = this.serviceFee > 0 && this.form.get('serviceFeeSource')?.value === 'FROM_SAVING';

    const bal = this.getSavingTypeBalance(insTypeId);
    const needed = (srvFromSaving && srvTypeId === insTypeId) ? (this.serviceFee + this.insuranceFee) : this.insuranceFee;
    return needed > bal;
  }

  get totalFromSavings(): number {
    let total = 0;
    if (this.feeDeductionMode === 'ON_APPROVAL') {
      if (this.form.get('serviceFeeSource')?.value === 'FROM_SAVING' && this.serviceFee > 0) {
        total += this.serviceFee;
      }
      if (this.form.get('insuranceFeeSource')?.value === 'FROM_SAVING' && this.insuranceFee > 0) {
        total += this.insuranceFee;
      }
    }
    return Math.round(total * 100) / 100;
  }

  get isFormValid(): boolean {
    if (!this.form || this.form.invalid) return false;

    const approvedAmt = Number(this.form.get('approvedAmount')?.value);
    const requestedAmt = Number(this.data.request.requestedAmount);
    if (!approvedAmt || approvedAmt <= 0 || approvedAmt > requestedAmt) {
      return false;
    }

    if (this.feeDeductionMode === 'ON_APPROVAL') {
      const srvSrc = this.form.get('serviceFeeSource')?.value;
      const srvAcc = this.form.get('serviceFeeAccountId')?.value;
      const srvTypeId = this.form.get('serviceFeeSavingTypeId')?.value;

      if (this.serviceFee > 0) {
        if (srvSrc === 'FROM_BANK') {
          if (!srvAcc) return false;
        } else if (srvSrc === 'FROM_SAVING') {
          if (!srvTypeId && this.savingBalances.length > 0) return false;
          if (this.hasInsufficientSavingsForServiceFee) return false;
        }
      }

      const insSrc = this.form.get('insuranceFeeSource')?.value;
      const insAcc = this.form.get('insuranceFeeAccountId')?.value;
      const insTypeId = this.form.get('insuranceFeeSavingTypeId')?.value;

      if (this.insuranceFee > 0) {
        if (insSrc === 'FROM_BANK') {
          if (!insAcc) return false;
        } else if (insSrc === 'FROM_SAVING') {
          if (!insTypeId && this.savingBalances.length > 0) return false;
          if (this.hasInsufficientSavingsForInsuranceFee) return false;
        }
      }
    }

    return true;
  }

  onConfirm(): void {
    if (!this.isFormValid) return;

    const val = this.form.value;
    const payload: LoanApprovalRequest = {
      approvedAmount: Number(val.approvedAmount),

      // Service Fee parameters
      serviceFeeSource: this.serviceFee > 0 ? val.serviceFeeSource : undefined,
      serviceFeeAccountId: (this.serviceFee > 0 && val.serviceFeeSource === 'FROM_BANK') ? val.serviceFeeAccountId : undefined,
      serviceFeeReferenceNo: (this.serviceFee > 0 && val.serviceFeeSource === 'FROM_BANK') ? val.serviceFeeReferenceNo?.trim() || undefined : undefined,
      serviceFeeSavingTypeId: (this.serviceFee > 0 && val.serviceFeeSource === 'FROM_SAVING') ? val.serviceFeeSavingTypeId : undefined,

      // Insurance Fee parameters
      insuranceFeeSource: this.insuranceFee > 0 ? val.insuranceFeeSource : undefined,
      insuranceFeeAccountId: (this.insuranceFee > 0 && val.insuranceFeeSource === 'FROM_BANK') ? val.insuranceFeeAccountId : undefined,
      insuranceFeeReferenceNo: (this.insuranceFee > 0 && val.insuranceFeeSource === 'FROM_BANK') ? val.insuranceFeeReferenceNo?.trim() || undefined : undefined,
      insuranceFeeSavingTypeId: (this.insuranceFee > 0 && val.insuranceFeeSource === 'FROM_SAVING') ? val.insuranceFeeSavingTypeId : undefined,
    };

    this.dialogRef.close(payload);
  }

  onCancel(): void {
    this.dialogRef.close(null);
  }
}
