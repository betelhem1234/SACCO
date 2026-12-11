import { Component, EventEmitter, Input, Output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSelectModule } from '@angular/material/select';
import { MatInputModule } from '@angular/material/input';
import { MatIconModule } from '@angular/material/icon';
import { MatButtonModule } from '@angular/material/button';

export type FilterPeriod = 'today' | 'this_week' | 'this_month' | 'this_year' | 'all' | 'custom';

@Component({
  selector: 'app-filter-bar',
  standalone: true,
  imports: [CommonModule, FormsModule, MatFormFieldModule, MatSelectModule, MatInputModule, MatIconModule, MatButtonModule],
  template: `
    <div class="flex flex-wrap items-center gap-4 bg-white p-4 rounded-xl border border-gray-100 shadow-sm">
      <mat-form-field appearance="outline" subscriptSizing="dynamic" class="w-48">
        <mat-label>Period</mat-label>
        <mat-select [(ngModel)]="period" (selectionChange)="emit()">
          <mat-option value="today">Today</mat-option>
          <mat-option value="this_week">This Week</mat-option>
          <mat-option value="this_month">This Month</mat-option>
          <mat-option value="this_year">This Year</mat-option>
          <mat-option value="all">All Time</mat-option>
          <mat-option value="custom">Custom Range</mat-option>
        </mat-select>
      </mat-form-field>

      <ng-container *ngIf="period === 'custom'">
        <mat-form-field appearance="outline" subscriptSizing="dynamic" class="w-40">
          <mat-label>Start Date</mat-label>
          <input matInput type="date" [(ngModel)]="customStart" (change)="emit()">
        </mat-form-field>
        <mat-form-field appearance="outline" subscriptSizing="dynamic" class="w-40">
          <mat-label>End Date</mat-label>
          <input matInput type="date" [(ngModel)]="customEnd" (change)="emit()">
        </mat-form-field>
      </ng-container>

      <mat-form-field appearance="outline" subscriptSizing="dynamic" class="flex-1 min-w-[200px]">
        <mat-label>{{ placeholder }}</mat-label>
        <input matInput [(ngModel)]="searchText" (keyup)="emit()" placeholder="Search...">
        <mat-icon matSuffix class="text-gray-400">search</mat-icon>
      </mat-form-field>
    </div>
  `
})
export class FilterBarComponent {
  @Input() showStatusFilter = false;
  @Input() placeholder = 'Search...';
  @Output() filterChanged = new EventEmitter<any>();

  period: FilterPeriod = 'this_month';
  customStart = '';
  customEnd = '';
  searchText = '';
  status = 'ALL';

  emit() {
    this.filterChanged.emit({
      period: this.period,
      customStart: this.period === 'custom' ? this.customStart : undefined,
      customEnd: this.period === 'custom' ? this.customEnd : undefined,
      searchText: this.searchText,
      status: this.status
    });
  }
}
