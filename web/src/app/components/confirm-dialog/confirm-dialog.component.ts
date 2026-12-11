import { Component, Inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { MatDialogRef, MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';

@Component({
  selector: 'app-confirm-dialog',
  standalone: true,
  imports: [CommonModule, MatDialogModule, MatButtonModule, MatIconModule],
  template: `
    <div class="px-6 py-4 max-w-sm">
      <div class="flex items-center space-x-3 mb-4 text-gray-800">
        <mat-icon style="color:#ef4444" *ngIf="data.isDanger">warning</mat-icon>
        <mat-icon style="color:#3b82f6" *ngIf="!data.isDanger">help_outline</mat-icon>
        <h2 class="text-xl font-semibold m-0" mat-dialog-title>{{ data.title || 'Confirm Action' }}</h2>
      </div>
      
      <mat-dialog-content class="!p-0 !m-0 mb-6 text-gray-600 text-sm leading-relaxed">
        <p>{{ data.message }}</p>
      </mat-dialog-content>
      
      <mat-dialog-actions class="!p-0 !m-0 flex justify-end space-x-2">
        <button mat-button mat-dialog-close class="text-gray-500">Cancel</button>
        <button mat-flat-button [mat-dialog-close]="true" [style.backgroundColor]="data.isDanger ? '#ef4444' : '#10b981'" style="color:white">
          {{ data.confirmText || 'Confirm' }}
        </button>
      </mat-dialog-actions>
    </div>
  `
})
export class ConfirmDialogComponent {
  constructor(
    public dialogRef: MatDialogRef<ConfirmDialogComponent>,
    @Inject(MAT_DIALOG_DATA) public data: { title?: string, message: string, confirmText?: string, isDanger?: boolean }
  ) {}
}
