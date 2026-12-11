import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatTableModule } from '@angular/material/table';
import { MatChipsModule } from '@angular/material/chips';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Store } from '@ngrx/store';
import { selectUser } from '../../state/auth/auth.selectors';
import { ApiService } from '../../services/api.service';
import { MemberExitApprovalDialogComponent } from './member-exit-approval-dialog.component';
import { MemberExitSavingsPayoutDialogComponent } from './member-exit-savings-payout-dialog.component';
import { MemberExitSharesPayoutDialogComponent } from './member-exit-shares-payout-dialog.component';
import { ConfirmDialogComponent } from '../confirm-dialog/confirm-dialog.component';

@Component({
  selector: 'app-member-exit-list',
  standalone: true,
  imports: [MatSnackBarModule, CommonModule, RouterModule, MatButtonModule, MatIconModule, MatTableModule, MatChipsModule, MatDialogModule, MatTooltipModule],
  template: `
    <div class="flex items-center justify-between mb-6">
      <div>
        <h1 class="text-2xl font-bold text-gray-800">Member Exit Requests</h1>
        <p class="text-gray-500 mt-1">Manage members leaving the SACCO.</p>
      </div>
      <button mat-flat-button color="primary" routerLink="/members/exits/new" class="!rounded-xl !py-2.5">
        <mat-icon>person_remove</mat-icon>
        Initiate Exit
      </button>
    </div>

    <div class="bg-white rounded-2xl shadow-sm border border-gray-100 overflow-hidden">
      <table mat-table [dataSource]="requests" class="w-full">
        <ng-container matColumnDef="date">
          <th mat-header-cell *matHeaderCellDef class="text-gray-500 font-medium"> Date </th>
          <td mat-cell *matCellDef="let r"> {{ r.requestDate | date:'mediumDate' }} </td>
        </ng-container>

        <ng-container matColumnDef="member">
          <th mat-header-cell *matHeaderCellDef class="text-gray-500 font-medium"> Member </th>
          <td mat-cell *matCellDef="let r">
            <div class="font-medium text-gray-900">{{ r.memberName }}</div>
          </td>
        </ng-container>

        <ng-container matColumnDef="savings">
          <th mat-header-cell *matHeaderCellDef class="text-gray-500 font-medium text-right"> Savings </th>
          <td mat-cell *matCellDef="let r" class="text-right"> {{ r.savingsAmount | number:'1.2-2' }} </td>
        </ng-container>

        <ng-container matColumnDef="shares">
          <th mat-header-cell *matHeaderCellDef class="text-gray-500 font-medium text-right"> Shares </th>
          <td mat-cell *matCellDef="let r" class="text-right"> {{ r.sharesAmount | number:'1.2-2' }} </td>
        </ng-container>

        <ng-container matColumnDef="fee">
          <th mat-header-cell *matHeaderCellDef class="text-gray-500 font-medium text-right"> Term. Fee </th>
          <td mat-cell *matCellDef="let r" class="text-right text-red-600"> {{ r.terminationFee | number:'1.2-2' }} </td>
        </ng-container>

        <ng-container matColumnDef="status">
          <th mat-header-cell *matHeaderCellDef class="text-gray-500 font-medium"> Status </th>
          <td mat-cell *matCellDef="let r">
            <mat-chip-set>
              <mat-chip [color]="r.status === 'PENDING' ? 'accent' : (r.status === 'APPROVED' ? 'primary' : 'warn')" highlighted>
                {{ r.status }}
              </mat-chip>
            </mat-chip-set>
          </td>
        </ng-container>

        <ng-container matColumnDef="actions">
          <th mat-header-cell *matHeaderCellDef class="text-right"></th>
          <td mat-cell *matCellDef="let r" class="text-right space-x-2">
            <button mat-stroked-button color="primary" *ngIf="r.status === 'PENDING' && canApprove" (click)="openApprovalDialog(r)">
              Approve
            </button>
            
            <button mat-flat-button color="accent" *ngIf="r.status === 'APPROVED' && !r.savingsPaid && canApprove" (click)="openSavingsPayoutDialog(r)">
              Payout Savings
            </button>
            <span *ngIf="(r.status === 'APPROVED' || r.status === 'COMPLETED') && r.savingsPaid" class="text-xs text-emerald-600 font-bold bg-emerald-50 px-2 py-1 rounded-md mx-1">Savings Paid</span>

            <button mat-flat-button color="accent" *ngIf="r.status === 'APPROVED' && !r.sharesPaid && canApprove" (click)="openSharesPayoutDialog(r)">
              Payout Shares
            </button>
            <span *ngIf="(r.status === 'APPROVED' || r.status === 'COMPLETED') && r.sharesPaid" class="text-xs text-emerald-600 font-bold bg-emerald-50 px-2 py-1 rounded-md mx-1">Shares Paid</span>

            <!-- Reverse Button -->
            <button mat-icon-button color="warn" matTooltip="Reverse Status" *ngIf="r.status !== 'PENDING' && canApprove" (click)="reverseRequest(r)">
              <mat-icon>undo</mat-icon>
            </button>

            <!-- Delete Button (Only for PENDING) -->
            <button mat-icon-button color="warn" matTooltip="Delete Request" *ngIf="r.status === 'PENDING' && canApprove" (click)="deleteRequest(r)">
              <mat-icon>delete</mat-icon>
            </button>

          </td>
        </ng-container>

        <tr mat-header-row *matHeaderRowDef="columns"></tr>
        <tr mat-row *matRowDef="let row; columns: columns;" class="hover:bg-gray-50 transition-colors"></tr>
        <tr class="mat-row" *matNoDataRow>
          <td class="mat-cell text-center py-8 text-gray-500" [attr.colspan]="columns.length">
            No exit requests found.
          </td>
        </tr>
      </table>
    </div>
  `
})
export class MemberExitListComponent implements OnInit {
  private api = inject(ApiService);
  private dialog = inject(MatDialog);
  private store = inject(Store);
  private snack = inject(MatSnackBar);
  
  requests: any[] = [];
  columns = ['date', 'member', 'savings', 'shares', 'fee', 'status', 'actions'];
  canApprove = false;

  ngOnInit() {
    this.loadData();
    this.store.select(selectUser).subscribe(user => {
      this.canApprove = (user?.roles?.includes('ROLE_SUPER_ADMIN') || user?.roles?.includes('ROLE_MANAGER')) ?? false;
    });
  }

  loadData() {
    this.api.getMemberExits().subscribe({
      next: (res: any[]) => this.requests = res.sort((a: any, b: any) => b.requestDate - a.requestDate),
      error: (err: any) => console.error(err)
    });
  }

  openApprovalDialog(req: any) {
    const ref = this.dialog.open(MemberExitApprovalDialogComponent, {
      width: '500px',
      data: req
    });
    ref.afterClosed().subscribe(res => {
      if (res) this.loadData();
    });
  }

  openSavingsPayoutDialog(req: any) {
    const ref = this.dialog.open(MemberExitSavingsPayoutDialogComponent, {
      width: '600px',
      data: req
    });
    ref.afterClosed().subscribe(res => {
      if (res) this.loadData();
    });
  }

  openSharesPayoutDialog(req: any) {
    const ref = this.dialog.open(MemberExitSharesPayoutDialogComponent, {
      width: '600px',
      data: req
    });
    ref.afterClosed().subscribe(res => {
      if (res) this.loadData();
    });
  }

  reverseRequest(req: any) {
    const ref = this.dialog.open(ConfirmDialogComponent, {
      data: {
        title: 'Reverse Member Exit',
        message: 'Are you sure you want to reverse this action? This will undo the last step, potentially rolling back financial journal entries and payouts.',
        isDanger: true,
        confirmText: 'Reverse'
      }
    });

    ref.afterClosed().subscribe(res => {
      if (res) {
        this.api.reverseMemberExit(req.id).subscribe({
          next: () => {
            this.snack.open('Action reversed successfully', 'Close', { duration: 4000 });
            this.loadData();
          },
          error: (err: any) => {
            this.snack.open(err.error?.message || 'Failed to reverse', 'Close', { duration: 4000 });
          }
        });
      }
    });
  }

  deleteRequest(req: any) {
    const ref = this.dialog.open(ConfirmDialogComponent, {
      data: {
        title: 'Delete Request',
        message: 'Are you sure you want to delete this pending member exit request?',
        isDanger: true,
        confirmText: 'Delete'
      }
    });

    ref.afterClosed().subscribe(res => {
      if (res) {
        this.api.deleteMemberExit(req.id).subscribe({
          next: () => {
            this.snack.open('Request deleted successfully', 'Close', { duration: 4000 });
            this.loadData();
          },
          error: (err: any) => {
            this.snack.open(err.error?.message || 'Failed to delete', 'Close', { duration: 4000 });
          }
        });
      }
    });
  }
}
