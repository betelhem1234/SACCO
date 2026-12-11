import { Component, Inject, OnInit, OnDestroy } from '@angular/core';
import { FormBuilder, FormGroup, Validators, ReactiveFormsModule, FormsModule } from '@angular/forms';
import { Store } from '@ngrx/store';
import { CommonModule } from '@angular/common';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatDialogModule, MatDialogRef, MAT_DIALOG_DATA } from '@angular/material/dialog';
import { MatTooltipModule } from '@angular/material/tooltip';
import { MatChipsModule } from '@angular/material/chips';
import { Observable, Subject, combineLatest } from 'rxjs';
import { takeUntil } from 'rxjs/operators';

import { LoanRequest, Member, SharedLoanType, Saving, Withdrawal, SharePurchase, WarrantyItem } from '@sacco/shared-models';
import { AppState } from '../../models/state.model';
import { submitLoanRequest } from '../../state/loan/loans.actions';
import { loadMembers } from '../../state/members/members.actions';
import { loadSavings } from '../../state/savings/savings.actions';
import { loadWithdrawals } from '../../state/withdrawals/withdrawals.actions';
import { loadSharePurchases } from '../../state/share-purchase/share-purchases.actions';
import { selectAllMembers } from '../../state/members/members.selectors';
import { selectAllLoanTypes } from '../../state/lookups/lookups.selectors';
import { selectAllSavings } from '../../state/savings/savings.selectors';
import { selectAllWithdrawals } from '../../state/withdrawals/withdrawals.selectors';
import { selectAllSharePurchases } from '../../state/share-purchase/share-purchases.selectors';

export interface WarrantyTypeOption {
  type: string;
  name: string;
  icon: string;
  description: string;
  badgeColor: string;
}

@Component({
  selector: 'app-loan-request-form',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    ReactiveFormsModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatButtonModule,
    MatIconModule,
    MatDialogModule,
    MatTooltipModule,
    MatChipsModule
  ],
  templateUrl: './loan-request-form.component.html',
  styleUrls: ['./loan-request-form.component.css']
})
export class LoanRequestFormComponent implements OnInit, OnDestroy {
  currentStep: 1 | 2 = 1;

  form!: FormGroup;
  members: Member[] = [];
  guarantorMembers: Member[] = [];
  loanTypes: SharedLoanType[] = [];
  allSavings: Saving[] = [];
  allWithdrawals: Withdrawal[] = [];
  allSharePurchases: SharePurchase[] = [];

  selectedMember: Member | null = null;
  selectedLoanType: SharedLoanType | null = null;

  // Real-time calculated member metrics
  memberSavings = 0;
  memberShares = 0;
  requiredSavingsAmount = 0;
  requiredSharesAmount = 0;
  maxAllowedLoanBySavings = 0;

  // Validation flags
  savingsMet = true;
  sharesMet = true;
  maxAmountMet = true;
  maxMonthsMet = true;
  membershipMonthsMet = true;

  warrantyTypes: WarrantyTypeOption[] = [
    {
      type: 'SAVINGS_PLEDGE',
      name: 'Member Savings Pledge',
      icon: 'savings',
      description: 'Pledge member savings balance as direct loan collateral',
      badgeColor: '#059669'
    },
    {
      type: 'GUARANTOR',
      name: 'Member / Personal Guarantor',
      icon: 'supervisor_account',
      description: 'Guaranteed by another SACCO member or personal guarantor',
      badgeColor: '#2563eb'
    },
    {
      type: 'PROPERTY_COLLATERAL',
      name: 'Real Estate / Property',
      icon: 'apartment',
      description: 'Building, residential house, commercial premises, or land title deed',
      badgeColor: '#7c3aed'
    },
    {
      type: 'VEHICLE_COLLATERAL',
      name: 'Vehicle / Automobile',
      icon: 'directions_car',
      description: 'Vehicle with registration title, plate number, and chassis details',
      badgeColor: '#d97706'
    },
    {
      type: 'SALARY_GUARANTEE',
      name: 'Salary / Payroll Deduction',
      icon: 'badge',
      description: 'Direct salary checkoff agreement with employer',
      badgeColor: '#0891b2'
    },
    {
      type: 'OTHER',
      name: 'Promissory Note / Other',
      icon: 'article',
      description: 'Promissory bond, group guarantee, or other security instrument',
      badgeColor: '#475569'
    }
  ];

  selectedWarrantyType: string = '';
  addedWarranties: WarrantyItem[] = [];

  // Active warranty item form controls
  warrantyForm!: FormGroup;

  private destroy$ = new Subject<void>();

  constructor(
    private store: Store<AppState>,
    private fb: FormBuilder,
    private dialogRef: MatDialogRef<LoanRequestFormComponent>,
    @Inject(MAT_DIALOG_DATA) public data: any
  ) {}

  ngOnInit(): void {
    // Initialise step 1 form
    this.form = this.fb.group({
      memberId: ['', Validators.required],
      loanTypeId: ['', Validators.required],
      requestedAmount: [null, [Validators.required, Validators.min(1)]],
      requestedMonths: [null, [Validators.required, Validators.min(1)]],
      purpose: ['']
    });

    // Initialise warranty item sub-form
    this.initWarrantyItemForm();

    // Dispatch lookup loads to ensure data freshness
    this.store.dispatch(loadMembers());
    this.store.dispatch(loadSavings());
    this.store.dispatch(loadWithdrawals());
    this.store.dispatch(loadSharePurchases());

    // Subscribe to state streams
    combineLatest([
      this.store.select(selectAllMembers),
      this.store.select(selectAllLoanTypes),
      this.store.select(selectAllSavings),
      this.store.select(selectAllWithdrawals),
      this.store.select(selectAllSharePurchases)
    ])
      .pipe(takeUntil(this.destroy$))
      .subscribe(([members, loanTypes, savings, withdrawals, purchases]) => {
        this.members = members ?? [];
        this.loanTypes = loanTypes ?? [];
        this.allSavings = savings ?? [];
        this.allWithdrawals = withdrawals ?? [];
        this.allSharePurchases = purchases ?? [];
        this.updateGuarantorList();
        this.recalculateLoanRules();
      });

    // Listen for form control changes
    this.form.get('memberId')?.valueChanges.pipe(takeUntil(this.destroy$)).subscribe(mId => {
      this.updateGuarantorList();
      this.recalculateLoanRules();
      // Default savings pledge to borrower if not set
      if (this.warrantyForm && !this.warrantyForm.get('pledgedMemberId')?.value) {
        this.warrantyForm.patchValue({ pledgedMemberId: mId });
      }
    });

    this.form.get('loanTypeId')?.valueChanges.pipe(takeUntil(this.destroy$)).subscribe(ltId => {
      this.selectedLoanType = this.loanTypes.find(l => l.id === ltId) || null;
      if (this.selectedLoanType?.maximumRepaymentMonths) {
        if (!this.form.get('requestedMonths')?.value) {
          this.form.patchValue({ requestedMonths: this.selectedLoanType.maximumRepaymentMonths });
        }
      }
      this.recalculateLoanRules();
    });

    this.form.get('requestedAmount')?.valueChanges.pipe(takeUntil(this.destroy$)).subscribe(() => {
      this.recalculateLoanRules();
    });

    this.form.get('requestedMonths')?.valueChanges.pipe(takeUntil(this.destroy$)).subscribe(() => {
      this.recalculateLoanRules();
    });
  }

  initWarrantyItemForm() {
    this.warrantyForm = this.fb.group({
      warrantyType: ['', Validators.required],
      warrantyAmount: [null, [Validators.required, Validators.min(1)]],
      warrantyDescription: [''],

      // Savings Pledge
      pledgedMemberId: [this.form?.get('memberId')?.value || ''],

      // Guarantor
      guarantorMemberId: [''],
      guarantorName: [''],
      guarantorPhone: [''],
      relationship: [''],
      guarantorMonthlySalary: [null],

      // Property
      propertyCategory: ['Residential'],
      propertyTitleNo: [''],
      propertyLocation: [''],
      propertyOwnerName: [''],

      // Vehicle
      vehiclePlateNo: [''],
      vehicleModel: [''],
      vehicleChassisNo: [''],

      // Salary Guarantee
      employerName: [''],
      employeeId: [''],
      monthlySalary: [null],

      // Other
      title: [''],
      referenceNo: ['']
    });

    // Watch guarantorMemberId change in sub-form
    this.warrantyForm.get('guarantorMemberId')?.valueChanges.pipe(takeUntil(this.destroy$)).subscribe(gmId => {
      if (gmId) {
        const gm = this.members.find(m => m.id === gmId);
        if (gm) {
          this.warrantyForm.patchValue({
            guarantorName: gm.fullName,
            guarantorPhone: gm.telephone || gm.phone || ''
          });
        }
      }
    });

    // Watch pledgedMemberId in savings pledge
    this.warrantyForm.get('pledgedMemberId')?.valueChanges.pipe(takeUntil(this.destroy$)).subscribe(pmId => {
      if (pmId) {
        const pmSavings = this.getMemberSavingsBalance(pmId);
        const rem = this.getRemainingLoanToCover();
        this.warrantyForm.patchValue({
          warrantyAmount: Math.min(rem > 0 ? rem : pmSavings, pmSavings)
        });
      }
    });
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  updateGuarantorList() {
    const currentMemberId = this.form.get('memberId')?.value;
    this.guarantorMembers = this.members.filter(m => m.id !== currentMemberId);
    this.selectedMember = this.members.find(m => m.id === currentMemberId) || null;
  }

  getMemberSavingsBalance(memberId: string): number {
    if (!memberId) return 0;
    const memberSavingsTotal = this.allSavings
      .filter(s => s.memberId === memberId && (s.status === 'POSTED' || !s.status))
      .reduce((sum, s) => sum + (s.savingAmount || 0), 0);
    const memberWithdrawalsTotal = this.allWithdrawals
      .filter(w => w.memberId === memberId && (w.status === 'POSTED' || w.status === 'APPROVED' || w.status === 'DISBURSED'))
      .reduce((sum, w) => sum + (w.amount || 0), 0);
    return Math.max(0, memberSavingsTotal - memberWithdrawalsTotal);
  }

  recalculateLoanRules() {
    const memberId = this.form.get('memberId')?.value;
    const loanTypeId = this.form.get('loanTypeId')?.value;
    const amount = Number(this.form.get('requestedAmount')?.value) || 0;
    const months = Number(this.form.get('requestedMonths')?.value) || 0;

    this.selectedMember = this.members.find(m => m.id === memberId) || null;
    this.selectedLoanType = this.loanTypes.find(l => l.id === loanTypeId) || null;

    if (!memberId) {
      this.memberSavings = 0;
      this.memberShares = 0;
      this.savingsMet = true;
      this.sharesMet = true;
      this.maxAmountMet = true;
      this.maxMonthsMet = true;
      return;
    }

    this.memberSavings = this.getMemberSavingsBalance(memberId);

    // Calculate total shares
    this.memberShares = this.allSharePurchases
      .filter(p => p.memberId === memberId && (p.status === 'POSTED' || !p.status))
      .reduce((sum, p) => sum + (p.totalAmount || 0), 0);

    if (this.selectedLoanType) {
      const reqSavingPct = this.selectedLoanType.requiredSavingPercentage || 0;
      const reqSharePct = this.selectedLoanType.requiredSharePercentage || 0;
      const maxAmt = this.selectedLoanType.requiredMaximumAmount || 0;
      const maxMonths = this.selectedLoanType.maximumRepaymentMonths || 0;

      // Required amounts
      this.requiredSavingsAmount = reqSavingPct > 0 ? (amount * reqSavingPct) / 100 : 0;
      this.requiredSharesAmount = reqSharePct > 0 ? (amount * reqSharePct) / 100 : 0;

      if (reqSavingPct > 0) {
        this.maxAllowedLoanBySavings = (this.memberSavings * 100) / reqSavingPct;
      } else {
        this.maxAllowedLoanBySavings = maxAmt > 0 ? maxAmt : 999999999;
      }

      // Validations
      this.savingsMet = reqSavingPct <= 0 || amount <= 0 || this.memberSavings >= this.requiredSavingsAmount;
      this.sharesMet = reqSharePct <= 0 || amount <= 0 || this.memberShares >= this.requiredSharesAmount;
      this.maxAmountMet = maxAmt <= 0 || amount <= 0 || amount <= maxAmt;
      this.maxMonthsMet = maxMonths <= 0 || months <= 0 || months <= maxMonths;
    } else {
      this.savingsMet = true;
      this.sharesMet = true;
      this.maxAmountMet = true;
      this.maxMonthsMet = true;
    }
  }

  isStep1Valid(): boolean {
    const memberId = this.form.get('memberId')?.value;
    const loanTypeId = this.form.get('loanTypeId')?.value;
    const amount = this.form.get('requestedAmount')?.value;
    const months = this.form.get('requestedMonths')?.value;

    return (
      !!memberId &&
      !!loanTypeId &&
      amount > 0 &&
      months > 0 &&
      this.savingsMet &&
      this.sharesMet &&
      this.maxAmountMet &&
      this.maxMonthsMet
    );
  }

  goToStep2() {
    if (!this.isStep1Valid()) return;
    this.currentStep = 2;
    // Default warranty type to SAVINGS_PLEDGE if none selected yet and list is empty
    if (!this.selectedWarrantyType && this.addedWarranties.length === 0) {
      this.selectWarrantyType('SAVINGS_PLEDGE');
    }
  }

  goToStep1() {
    this.currentStep = 1;
  }

  selectWarrantyType(type: string) {
    this.selectedWarrantyType = type;
    this.warrantyForm.patchValue({ warrantyType: type });

    const remainingToCover = this.getRemainingLoanToCover();

    if (type === 'SAVINGS_PLEDGE') {
      const pmId = this.warrantyForm.get('pledgedMemberId')?.value || this.form.get('memberId')?.value;
      const pmSavings = this.getMemberSavingsBalance(pmId);
      const suggested = Math.min(remainingToCover > 0 ? remainingToCover : pmSavings, pmSavings);
      this.warrantyForm.patchValue({
        pledgedMemberId: pmId,
        warrantyAmount: suggested > 0 ? suggested : null,
        warrantyDescription: 'Pledged against member active savings balance'
      });
    } else if (type === 'SALARY_GUARANTEE') {
      this.warrantyForm.patchValue({
        warrantyAmount: remainingToCover > 0 ? remainingToCover : null,
        warrantyDescription: 'Monthly payroll deduction agreement guarantee'
      });
    } else {
      if (remainingToCover > 0 && !this.warrantyForm.get('warrantyAmount')?.value) {
        this.warrantyForm.patchValue({ warrantyAmount: remainingToCover });
      }
    }
  }

  isCurrentWarrantyItemValid(): boolean {
    const type = this.selectedWarrantyType;
    const amount = Number(this.warrantyForm.get('warrantyAmount')?.value) || 0;
    if (!type || amount <= 0) return false;

    if (type === 'SAVINGS_PLEDGE') {
      const pmId = this.warrantyForm.get('pledgedMemberId')?.value;
      const pmSavings = this.getMemberSavingsBalance(pmId);
      return !!pmId && amount > 0 && amount <= pmSavings;
    }
    if (type === 'GUARANTOR') {
      const gName = this.warrantyForm.get('guarantorName')?.value;
      const gMemberId = this.warrantyForm.get('guarantorMemberId')?.value;
      const gPhone = this.warrantyForm.get('guarantorPhone')?.value;
      return (!!gName || !!gMemberId) && !!gPhone && amount > 0;
    }
    if (type === 'PROPERTY_COLLATERAL') {
      const title = this.warrantyForm.get('propertyTitleNo')?.value;
      const loc = this.warrantyForm.get('propertyLocation')?.value;
      return !!title && !!loc && amount > 0;
    }
    if (type === 'VEHICLE_COLLATERAL') {
      const plate = this.warrantyForm.get('vehiclePlateNo')?.value;
      return !!plate && amount > 0;
    }
    if (type === 'SALARY_GUARANTEE') {
      const employer = this.warrantyForm.get('employerName')?.value;
      const salary = Number(this.warrantyForm.get('monthlySalary')?.value) || 0;
      return !!employer && salary > 0 && amount > 0;
    }
    return amount > 0;
  }

  addWarrantyItem() {
    if (!this.isCurrentWarrantyItemValid()) return;

    const val = this.warrantyForm.value;
    const type = this.selectedWarrantyType;
    const pledgedMember = this.members.find(m => m.id === val.pledgedMemberId);
    const guarantorMember = this.members.find(m => m.id === val.guarantorMemberId);

    const item: WarrantyItem = {
      id: 'war_' + Math.random().toString(36).substr(2, 9),
      warrantyType: type,
      warrantyAmount: Number(val.warrantyAmount) || 0,
      warrantyDescription: val.warrantyDescription || '',

      // Savings Pledge
      pledgedMemberId: val.pledgedMemberId || undefined,
      pledgedMemberName: pledgedMember ? pledgedMember.fullName : undefined,
      pledgedMemberAvailableSavings: val.pledgedMemberId ? this.getMemberSavingsBalance(val.pledgedMemberId) : undefined,

      // Guarantor
      guarantorMemberId: val.guarantorMemberId || undefined,
      guarantorName: val.guarantorName || guarantorMember?.fullName,
      guarantorPhone: val.guarantorPhone,
      relationship: val.relationship,
      guarantorMonthlySalary: val.guarantorMonthlySalary ? Number(val.guarantorMonthlySalary) : undefined,

      // Property
      propertyCategory: val.propertyCategory,
      propertyTitleNo: val.propertyTitleNo,
      propertyLocation: val.propertyLocation,
      propertyOwnerName: val.propertyOwnerName,

      // Vehicle
      vehiclePlateNo: val.vehiclePlateNo,
      vehicleModel: val.vehicleModel,
      vehicleChassisNo: val.vehicleChassisNo,

      // Salary Guarantee
      employerName: val.employerName,
      employeeId: val.employeeId,
      monthlySalary: val.monthlySalary ? Number(val.monthlySalary) : undefined,

      // Other
      title: val.title,
      referenceNo: val.referenceNo
    };

    this.addedWarranties = [...this.addedWarranties, item];

    // Reset sub-form fields for next addition
    this.initWarrantyItemForm();
    const rem = this.getRemainingLoanToCover();
    if (rem > 0) {
      this.selectWarrantyType('SAVINGS_PLEDGE');
    } else {
      this.selectedWarrantyType = '';
    }
  }

  removeWarrantyItem(index: number) {
    this.addedWarranties = this.addedWarranties.filter((_, i) => i !== index);
  }

  get totalWarrantyValuation(): number {
    return this.addedWarranties.reduce((sum, w) => sum + (w.warrantyAmount || 0), 0);
  }

  getRemainingLoanToCover(): number {
    const reqAmount = Number(this.form.get('requestedAmount')?.value) || 0;
    return Math.max(0, reqAmount - this.totalWarrantyValuation);
  }

  getWarrantyRatio(): number {
    const reqAmount = Number(this.form.get('requestedAmount')?.value) || 0;
    if (reqAmount <= 0 || this.totalWarrantyValuation <= 0) return 0;
    return Math.round((this.totalWarrantyValuation / reqAmount) * 100);
  }

  getWarrantyBadgeName(type: string): string {
    const match = this.warrantyTypes.find(t => t.type === type);
    return match ? match.name : type;
  }

  getWarrantyBadgeColor(type: string): string {
    const match = this.warrantyTypes.find(t => t.type === type);
    return match ? match.badgeColor : '#475569';
  }

  getWarrantyBadgeIcon(type: string): string {
    const match = this.warrantyTypes.find(t => t.type === type);
    return match ? match.icon : 'security';
  }

  isStep2Valid(): boolean {
    return this.addedWarranties.length > 0 && this.totalWarrantyValuation > 0;
  }

  submit() {
    if (!this.isStep1Valid() || !this.isStep2Valid()) return;

    const val = this.form.value;
    const firstWarranty = this.addedWarranties[0];

    const request: LoanRequest = {
      memberId: val.memberId,
      loanTypeId: val.loanTypeId,
      requestedAmount: val.requestedAmount,
      requestedMonths: val.requestedMonths,
      purpose: val.purpose,
      status: 'PENDING',
      warranties: JSON.stringify(this.addedWarranties),
      warrantyType: this.addedWarranties.length === 1 ? firstWarranty.warrantyType : 'MULTIPLE',
      warrantyAmount: this.totalWarrantyValuation,
      warrantyDescription: this.addedWarranties
        .map(w => `${this.getWarrantyBadgeName(w.warrantyType)}: ${w.warrantyDescription || w.guarantorName || w.propertyTitleNo || w.pledgedMemberName || ''} (${(w.warrantyAmount || 0).toLocaleString()} ETB)`)
        .join('; '),
      guarantorMemberId: firstWarranty?.guarantorMemberId,
      guarantorName: firstWarranty?.guarantorName,
      guarantorPhone: firstWarranty?.guarantorPhone,
      propertyTitleNo: firstWarranty?.propertyTitleNo,
      propertyLocation: firstWarranty?.propertyLocation,
      vehiclePlateNo: firstWarranty?.vehiclePlateNo,
      employerName: firstWarranty?.employerName,
      monthlySalary: firstWarranty?.monthlySalary
    };

    this.store.dispatch(submitLoanRequest({ request }));
    this.dialogRef.close(true);
  }

  onCancel() {
    this.dialogRef.close();
  }
}


