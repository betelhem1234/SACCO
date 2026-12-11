import { Component, Inject, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { MAT_DIALOG_DATA, MatDialogRef, MatDialogModule } from '@angular/material/dialog';
import { MatButtonModule } from '@angular/material/button';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { Store } from '@ngrx/store';
import { selectUser } from '../../state/auth/auth.selectors';
import { ApiService } from '../../services/api.service';
import { take } from 'rxjs';

@Component({
  selector: 'app-member-exit-approval-dialog',
  standalone: true,
  imports: [MatSnackBarModule, CommonModule, ReactiveFormsModule, MatDialogModule, MatButtonModule],
  template: `
    <h2 mat-dialog-title>Approve Member Exit</h2>
    <mat-dialog-content>
      <div class="mb-4 text-gray-600">
        You are approving the exit of <strong class="text-gray-900">{{ data.memberName }}</strong>.
      </div>
      
      <div class="bg-gray-50 rounded-lg p-4 mb-6 grid grid-cols-2 gap-4">
        <div>
          <div class="text-xs text-gray-500 uppercase tracking-wider font-semibold">Total Savings</div>
          <div class="text-lg font-bold text-gray-900">{{ data.savingsAmount | number:'1.2-2' }}</div>
        </div>
        <div>
          <div class="text-xs text-gray-500 uppercase tracking-wider font-semibold">Total Shares</div>
          <div class="text-lg font-bold text-gray-900">{{ data.sharesAmount | number:'1.2-2' }}</div>
        </div>
        <div class="col-span-2 pt-2 border-t border-gray-200">
          <div class="text-xs text-red-500 uppercase tracking-wider font-semibold">Calculated Fee</div>
          <div class="text-lg font-bold text-red-600">{{ data.terminationFee | number:'1.2-2' }}</div>
        </div>
      </div>
      
      <p class="text-sm text-gray-500 mt-2">
        Approval will change the member's status to Exited. You will configure the fee and payout method in the next step.
      </p>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancel</button>
      <button mat-flat-button color="primary" [disabled]="submitting" (click)="submit()">
        {{ submitting ? 'Processing...' : 'Approve Exit' }}
      </button>
    </mat-dialog-actions>
  `
})
export class MemberExitApprovalDialogComponent {
  private api = inject(ApiService);
  private snack = inject(MatSnackBar);
  private store = inject(Store);
  
  submitting = false;
  userId = '';

  constructor(
    @Inject(MAT_DIALOG_DATA) public data: any,
    private dialogRef: MatDialogRef<MemberExitApprovalDialogComponent>
  ) {
    this.store.select(selectUser).pipe(take(1)).subscribe(u => {
      if (u) this.userId = (u as any).id;
    });
  }

  submit() {
    this.submitting = true;
    const payload = { approvedBy: this.userId };

    this.api.approveMemberExit(this.data.id, payload).subscribe({
      next: () => {
        this.snack.open('Member exit approved.', 'Close', { duration: 3000 });
        this.dialogRef.close(true);
      },
      error: (err: any) => {
        this.snack.open(err.error?.message || 'Approval failed', 'Close', { duration: 5000 });
        this.submitting = false;
      }
    });
  }
}
