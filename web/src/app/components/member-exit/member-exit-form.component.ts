import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule, Router } from '@angular/router';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { ApiService } from '../../services/api.service';

@Component({
  selector: 'app-member-exit-form',
  standalone: true,
  imports: [MatSnackBarModule, CommonModule, RouterModule, ReactiveFormsModule, MatButtonModule, MatIconModule, MatSelectModule, MatFormFieldModule, MatInputModule],
  template: `
    <div class="flex items-center gap-4 mb-6">
      <button mat-icon-button routerLink="/members/exits" class="bg-white shadow-sm border border-gray-100">
        <mat-icon>arrow_back</mat-icon>
      </button>
      <div>
        <h1 class="text-2xl font-bold text-gray-800">Initiate Member Exit</h1>
        <p class="text-gray-500 mt-1">Calculate and request a member termination.</p>
      </div>
    </div>

    <div class="bg-white rounded-2xl shadow-sm border border-gray-100 p-8 max-w-3xl">
      <form [formGroup]="form" (ngSubmit)="submit()" class="space-y-6">
        
        <div class="form-group">
          <label class="block text-sm font-semibold text-gray-700 mb-1.5">Select Member <span class="text-red-500">*</span></label>
          <mat-form-field appearance="outline" class="w-full m-0">
            <mat-select formControlName="memberId" (selectionChange)="onMemberSelected($event.value)" placeholder="Choose a member">
              <mat-option *ngFor="let m of members" [value]="m.id">
                {{ m.fullName }} ({{ m.idNumbe || m.memberid || m.id?.slice(0,8) }})
              </mat-option>
            </mat-select>
          </mat-form-field>
        </div>

        <div class="form-group">
          <label class="block text-sm font-semibold text-gray-700 mb-1.5">Reason for Leaving</label>
          <mat-form-field appearance="outline" class="w-full m-0">
            <textarea matInput formControlName="reason" rows="3" placeholder="Enter reason..."></textarea>
          </mat-form-field>
        </div>

        <div *ngIf="calculationError" class="p-4 bg-red-50 text-red-700 rounded-xl border border-red-100">
          <div class="font-semibold flex items-center gap-2">
            <mat-icon class="text-red-500">error</mat-icon> Cannot Proceed
          </div>
          <div class="mt-1 ml-8">{{ calculationError }}</div>
        </div>

        <div *ngIf="calculatedData" class="bg-emerald-50 border border-emerald-100 rounded-xl p-6">
          <h3 class="text-emerald-800 font-bold mb-4 flex items-center gap-2">
            <mat-icon>calculate</mat-icon> Exit Calculation Summary
          </h3>
          <div class="grid grid-cols-2 gap-y-4 gap-x-8">
            <div class="flex justify-between border-b border-emerald-100 pb-2">
              <span class="text-emerald-700">Total Savings</span>
              <span class="font-semibold text-emerald-900">{{ calculatedData.savingsAmount | number:'1.2-2' }}</span>
            </div>
            <div class="flex justify-between border-b border-emerald-100 pb-2">
              <span class="text-emerald-700">Total Shares</span>
              <span class="font-semibold text-emerald-900">{{ calculatedData.sharesAmount | number:'1.2-2' }}</span>
            </div>
            <div class="flex justify-between border-b border-emerald-100 pb-2 col-span-2">
              <span class="text-emerald-700 font-medium">Termination Fee</span>
              <span class="font-bold text-red-600">{{ calculatedData.terminationFee | number:'1.2-2' }}</span>
            </div>
          </div>
        </div>

        <div class="pt-4 flex justify-end gap-3">
          <button type="button" mat-button routerLink="/members/exits">Cancel</button>
          <button type="submit" mat-flat-button color="primary" [disabled]="form.invalid || submitting || calculationError || !calculatedData">
            {{ submitting ? 'Submitting...' : 'Submit Request' }}
          </button>
        </div>

      </form>
    </div>
  `
})
export class MemberExitFormComponent implements OnInit {
  private fb = inject(FormBuilder);
  private api = inject(ApiService);
  private router = inject(Router);
  private snack = inject(MatSnackBar);

  members: any[] = [];
  form: FormGroup = this.fb.group({
    memberId: ['', Validators.required],
    reason: ['']
  });

  calculatedData: any = null;
  calculationError: string | null = null;
  submitting = false;

  ngOnInit() {
    this.api.getMembers().subscribe({
      next: (res: any[]) => this.members = res,
      error: (err: any) => console.error(err)
    });
  }

  onMemberSelected(memberId: string) {
    this.calculatedData = null;
    this.calculationError = null;
    if (!memberId) return;

    this.api.calculateMemberExit(memberId).subscribe({
      next: (res: any) => {
        this.calculatedData = res;
      },
      error: (err: any) => {
        this.calculationError = err.error?.message || 'Error calculating exit metrics.';
      }
    });
  }

  submit() {
    if (this.form.invalid || !this.calculatedData) return;
    this.submitting = true;
    
    const payload = {
      ...this.form.value,
      savingsAmount: this.calculatedData.savingsAmount,
      sharesAmount: this.calculatedData.sharesAmount,
      terminationFee: this.calculatedData.terminationFee
    };

    this.api.requestMemberExit(payload).subscribe({
      next: () => {
        this.snack.open('Exit request submitted for approval.', 'Close', { duration: 3000 });
        this.router.navigate(['/members/exits']);
      },
      error: (err: any) => {
        this.snack.open(err.error?.message || 'Failed to submit', 'Close', { duration: 5000 });
        this.submitting = false;
      }
    });
  }
}
