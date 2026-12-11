import { Component, Inject, OnInit, Optional } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule, ActivatedRoute, Router } from '@angular/router';
import { Store } from '@ngrx/store';
import { MatDialogRef, MAT_DIALOG_DATA, MatDialogModule, MatDialog } from '@angular/material/dialog';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatChipsModule } from '@angular/material/chips';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Observable, combineLatest } from 'rxjs';
import { take } from 'rxjs/operators';

import { LoanRequest, Member, SharedLoanType, WarrantyItem } from '@sacco/shared-models';
import { LoanApproveDialogComponent } from '../loan-approve-dialog/loan-approve-dialog.component';
import { AppState } from '../../models/state.model';
import { selectAllRequests } from '../../state/loan/loans.selectors';
import { selectAllMembers } from '../../state/members/members.selectors';
import { selectAllLoanTypes } from '../../state/lookups/lookups.selectors';
import { selectAllSavings } from '../../state/savings/savings.selectors';
import { selectAllWithdrawals } from '../../state/withdrawals/withdrawals.selectors';
import { selectAllSharePurchases } from '../../state/share-purchase/share-purchases.selectors';
import { selectPermissions, selectRoles } from '../../state/auth/auth.selectors';
import { ApiService } from '../../services/api.service';
import {
  loadLoanRequests,
  approveLoanRequest,
  rejectLoanRequest,
  verifyLoanDocs,
  auditLoanReview,
  reverseLoanStage
} from '../../state/loan/loans.actions';
import { loadMembers } from '../../state/members/members.actions';
import { loadSavings } from '../../state/savings/savings.actions';
import { loadWithdrawals } from '../../state/withdrawals/withdrawals.actions';
import { loadSharePurchases } from '../../state/share-purchase/share-purchases.actions';

export interface LoanRequestDetailData {
  request: LoanRequest;
  memberName?: string;
  loanTypeName?: string;
}

@Component({
  selector: 'app-loan-request-detail',
  standalone: true,
  imports: [
    CommonModule,
    RouterModule,
    MatDialogModule,
    MatButtonModule,
    MatIconModule,
    MatChipsModule,
    MatTooltipModule
  ],
  templateUrl: './loan-request-detail.component.html',
  styleUrls: ['./loan-request-detail.component.css']
})
export class LoanRequestDetailComponent implements OnInit {
  request: LoanRequest | null = null;
  borrowerMember: Member | null = null;
  loanType: SharedLoanType | null = null;
  permissions: string[] = [];

  requireDocVerification = false;
  requireAuditorReview = false;
  userRoles: string[] = [];
  isSuperAdmin = false;

  memberSavingsBalance = 0;
  memberShareCapital = 0;
  loading = true;
  isDialog = false;

  constructor(
    private store: Store<AppState>,
    private route: ActivatedRoute,
    private router: Router,
    private api: ApiService,
    private dialog: MatDialog,
    @Optional() public dialogRef?: MatDialogRef<LoanRequestDetailComponent>,
    @Optional() @Inject(MAT_DIALOG_DATA) public dialogData?: LoanRequestDetailData
  ) {
    this.isDialog = !!this.dialogRef;
  }

  ngOnInit(): void {
    // Ensure supporting state data is loaded
    this.store.dispatch(loadLoanRequests());
    this.store.dispatch(loadMembers());
    this.store.dispatch(loadSavings());
    this.store.dispatch(loadWithdrawals());
    this.store.dispatch(loadSharePurchases());

    this.store.select(selectPermissions).subscribe(p => {
      this.permissions = p || [];
    });

    this.store.select(selectRoles).subscribe(roles => {
      const r = roles || [];
      this.isSuperAdmin = r.some(role => role === 'ROLE_SUPER_ADMIN' || role === 'SUPER_ADMIN' || role === 'ROLE_MANAGER' || role === 'MANAGER');
    });

    this.api.getSettings().subscribe(settings => {
      if (settings) {
        this.requireDocVerification = settings['loan_require_doc_verification'] === 'true';
        this.requireAuditorReview = settings['loan_require_auditor_review'] === 'true';
      }
    });

    if (this.dialogData?.request) {
      this.request = this.dialogData.request;
      this.enrichData(this.request);
    } else {
      const requestId = this.route.snapshot.paramMap.get('id');
      if (requestId) {
        this.store.select(selectAllRequests).subscribe(requests => {
          const found = requests.find(r => r.id === requestId);
          if (found) {
            this.request = found;
            this.enrichData(found);
          }
        });
      }
    }
  }

  private enrichData(req: LoanRequest) {
    combineLatest([
      this.store.select(selectAllMembers),
      this.store.select(selectAllLoanTypes),
      this.store.select(selectAllSavings),
      this.store.select(selectAllWithdrawals),
      this.store.select(selectAllSharePurchases)
    ]).pipe(take(1)).subscribe(([members, loanTypes, savings, withdrawals, shares]) => {
      this.borrowerMember = members.find(m => m.id === req.memberId) || null;
      this.loanType = loanTypes.find(lt => lt.id === req.loanTypeId) || null;

      if (req.memberId) {
        const memSavings = savings
          .filter(s => s.memberId === req.memberId && (s.status === 'POSTED' || !s.status))
          .reduce((sum, s) => sum + (Number((s as any).savingAmount || (s as any).amount) || 0), 0);
        const memWithdrawals = withdrawals
          .filter(w => w.memberId === req.memberId && (w.status === 'POSTED' || w.status === 'APPROVED' || w.status === 'DISBURSED'))
          .reduce((sum, w) => sum + (Number(w.amount) || 0), 0);
        this.memberSavingsBalance = Math.max(0, memSavings - memWithdrawals);

        this.memberShareCapital = shares
          .filter(sp => sp.memberId === req.memberId && (sp.status === 'POSTED' || !sp.status))
          .reduce((sum, sp) => sum + (Number((sp as any).totalAmount || (sp as any).amount) || 0), 0);
      }
      this.loading = false;
    });
  }

  get parsedWarranties(): WarrantyItem[] {
    if (!this.request) return [];
    if (this.request.warranties) {
      try {
        const parsed = JSON.parse(this.request.warranties);
        if (Array.isArray(parsed) && parsed.length > 0) {
          return parsed;
        }
      } catch (e) {
        console.error('Error parsing warranties JSON', e);
      }
    }

    // Fallback for legacy single-item fields
    if (this.request.warrantyType || this.request.warrantyAmount) {
      return [{
        id: 'legacy-item',
        warrantyType: (this.request.warrantyType as any) || 'OTHER',
        warrantyAmount: Number(this.request.warrantyAmount) || 0,
        warrantyDescription: this.request.warrantyDescription || '',
        guarantorName: this.request.guarantorName,
        guarantorPhone: this.request.guarantorPhone,
        guarantorMemberId: this.request.guarantorMemberId,
        propertyTitleNo: this.request.propertyTitleNo,
        propertyLocation: this.request.propertyLocation,
        vehiclePlateNo: this.request.vehiclePlateNo,
        employerName: this.request.employerName,
        monthlySalary: this.request.monthlySalary
      }];
    }

    return [];
  }

  get totalWarrantyValue(): number {
    return this.parsedWarranties.reduce((sum, item) => sum + (Number(item.warrantyAmount) || 0), 0);
  }

  get coverageRatio(): number {
    const reqAmount = Number(this.request?.requestedAmount) || 0;
    if (reqAmount <= 0) return 0;
    return Math.round((this.totalWarrantyValue / reqAmount) * 100);
  }

  get isFullyCovered(): boolean {
    return this.coverageRatio >= 100;
  }

  get requiredSavingsAmount(): number {
    if (!this.loanType || !this.loanType.requiredSavingPercentage || !this.request) return 0;
    return (Number(this.request.requestedAmount) || 0) * (this.loanType.requiredSavingPercentage / 100);
  }

  get hasSavingsShortfall(): boolean {
    if (this.requiredSavingsAmount <= 0) return false;
    return this.memberSavingsBalance < this.requiredSavingsAmount;
  }

  get interestRateDisplay(): string {
    if (!this.loanType) return 'Standard';
    const rate = this.borrowerMember?.isMale
      ? this.loanType.maleInterestAmount
      : (this.loanType.femaleInterestAmount || this.loanType.maleInterestAmount);
    return `${rate || 0}% p.a.`;
  }

  get borrowerPhone(): string {
    return this.borrowerMember?.phone || this.borrowerMember?.telephone || 'N/A';
  }

  get maxRepaymentMonthsDisplay(): string {
    return this.loanType?.maximumRepaymentMonths ? `${this.loanType.maximumRepaymentMonths} mo` : 'No limit';
  }

  get maxAmountDisplay(): string {
    return this.loanType?.requiredMaximumAmount ? `${Number(this.loanType.requiredMaximumAmount).toLocaleString()} ETB` : 'Unlimited';
  }

  get isMemberActive(): boolean {
    return this.borrowerMember?.membersipStatus === 1 || !this.borrowerMember?.membersipStatus;
  }

  getWarrantyTypeInfo(type: string): { label: string; icon: string; bg: string; text: string; border: string } {
    switch (type) {
      case 'SAVINGS_PLEDGE':
        return {
          label: 'Member Savings Pledge',
          icon: 'savings',
          bg: 'bg-emerald-50',
          text: 'text-emerald-700',
          border: 'border-emerald-200'
        };
      case 'GUARANTOR':
        return {
          label: 'Personal / Member Guarantor',
          icon: 'people',
          bg: 'bg-indigo-50',
          text: 'text-indigo-700',
          border: 'border-indigo-200'
        };
      case 'PROPERTY_COLLATERAL':
        return {
          label: 'Real Estate / Land',
          icon: 'home_work',
          bg: 'bg-cyan-50',
          text: 'text-cyan-700',
          border: 'border-cyan-200'
        };
      case 'VEHICLE_COLLATERAL':
        return {
          label: 'Vehicle / Automobile',
          icon: 'directions_car',
          bg: 'bg-amber-50',
          text: 'text-amber-700',
          border: 'border-amber-200'
        };
      case 'SALARY_GUARANTEE':
        return {
          label: 'Salary / Payroll Deduction',
          icon: 'work',
          bg: 'bg-blue-50',
          text: 'text-blue-700',
          border: 'border-blue-200'
        };
      case 'OTHER':
      default:
        return {
          label: 'Other / Promissory Note',
          icon: 'description',
          bg: 'bg-slate-50',
          text: 'text-slate-700',
          border: 'border-slate-200'
        };
    }
  }

  get canVerifyDocs(): boolean {
    if (!this.request || this.request.status !== 'PENDING') return false;
    return this.isSuperAdmin || this.permissions.includes('LOAN_DOC_VERIFY');
  }

  get canAuditReview(): boolean {
    if (!this.request || (this.request.status !== 'DOC_VERIFIED' && this.request.status !== 'PENDING')) return false;
    return this.isSuperAdmin || this.permissions.includes('LOAN_AUDIT_REVIEW');
  }

  get canApprove(): boolean {
    if (!this.request || this.request.status === 'APPROVED' || this.request.status === 'REJECTED') return false;
    if (this.requireDocVerification && this.request.status === 'PENDING') return false;
    if (this.requireAuditorReview && this.request.status !== 'AUDITED') return false;
    return this.isSuperAdmin || this.permissions.includes('LOAN_APPROVE');
  }

  get canReject(): boolean {
    if (!this.request || this.request.status === 'APPROVED' || this.request.status === 'REJECTED') return false;
    return this.isSuperAdmin || this.permissions.includes('LOAN_REJECT');
  }

  get canReverse(): boolean {
    if (!this.request) return false;
    const status = this.request.status;
    if (status === 'PENDING') return false;
    if (status === 'APPROVED') {
      return this.isSuperAdmin || this.permissions.includes('LOAN_APPROVE');
    }
    if (status === 'AUDITED') {
      return this.isSuperAdmin || this.permissions.includes('LOAN_AUDIT_REVIEW') || this.permissions.includes('LOAN_APPROVE');
    }
    if (status === 'DOC_VERIFIED') {
      return this.isSuperAdmin || this.permissions.includes('LOAN_DOC_VERIFY') || this.permissions.includes('LOAN_APPROVE');
    }
    if (status === 'REJECTED') {
      return this.isSuperAdmin || this.permissions.includes('LOAN_REJECT') || this.permissions.includes('LOAN_APPROVE');
    }
    return false;
  }

  get reverseButtonLabel(): string {
    if (!this.request) return 'Reverse';
    switch (this.request.status) {
      case 'APPROVED': return 'Reverse Approval';
      case 'AUDITED': return 'Reverse Audit Review';
      case 'DOC_VERIFIED': return 'Reverse Verification';
      case 'REJECTED': return 'Reopen / Reverse Rejection';
      default: return 'Reverse Stage';
    }
  }

  get pendingPrerequisiteMessage(): string | null {
    if (!this.request || this.request.status === 'APPROVED' || this.request.status === 'REJECTED') return null;
    if (this.request.status === 'PENDING' && this.requireDocVerification) {
      return 'Document verification is required before committee approval.';
    }
    if ((this.request.status === 'DOC_VERIFIED' || this.request.status === 'PENDING') && this.requireAuditorReview) {
      return 'Auditor compliance review is required before committee approval.';
    }
    return null;
  }

  // Workflow Actions
  onReverse(): void {
    if (!this.request?.id) return;
    const promptMsg = `Are you sure you want to ${this.reverseButtonLabel.toLowerCase()}? Enter an optional reason/note:`;
    const reason = prompt(promptMsg, '');
    if (reason === null) return;
    this.store.dispatch(reverseLoanStage({ requestId: this.request.id, reason: reason.trim() || undefined }));
    this.close();
  }
  onVerifyDocs(): void {
    if (!this.request?.id) return;
    const note = prompt('Enter document verification notes (optional):', this.request.docVerificationNote || '');
    if (note !== null) {
      this.store.dispatch(verifyLoanDocs({ requestId: this.request.id, note: note.trim() }));
      this.close();
    }
  }

  onAuditReview(): void {
    if (!this.request?.id) return;
    const note = prompt('Enter auditor compliance remarks (optional):', this.request.auditNote || '');
    if (note !== null) {
      this.store.dispatch(auditLoanReview({ requestId: this.request.id, note: note.trim() }));
      this.close();
    }
  }

  onApprove(): void {
    if (!this.request?.id) return;
    const borrowerName = this.borrowerMember?.fullName || this.dialogData?.memberName || 'the applicant';

    const dialogRef = this.dialog.open(LoanApproveDialogComponent, {
      width: '90vw',
      maxWidth: '820px',
      data: {
        request: this.request,
        memberName: borrowerName,
        loanTypeName: this.loanType?.name || this.dialogData?.loanTypeName
      }
    });

    dialogRef.afterClosed().subscribe((payload) => {
      if (payload) {
        this.store.dispatch(approveLoanRequest({ requestId: this.request!.id!, payload }));
        this.close();
      }
    });
  }

  onReject(): void {
    if (!this.request?.id) return;
    {
      this.store.dispatch(rejectLoanRequest({ requestId: this.request.id }));
      this.close();
    }
  }

  onPrint(): void {
    window.print();
  }

  close(): void {
    if (this.dialogRef) {
      this.dialogRef.close();
    } else {
      this.router.navigate(['/loans/requests']);
    }
  }
}
