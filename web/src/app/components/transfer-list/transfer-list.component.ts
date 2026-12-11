import { Component, OnInit, inject, AfterViewInit, ViewChild } from '@angular/core';
import { Store } from '@ngrx/store';
import { VoucherService } from '../../services/voucher.service';
import { VoucherDialogComponent } from '../voucher-dialog/voucher-dialog.component';
import { combineLatest, map, Observable } from 'rxjs';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { PERIOD_PRESETS, periodWindow, PeriodWindow } from '../../utils/finance-format';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatTableDataSource, MatTableModule } from '@angular/material/table';
import { MatPaginator, MatPaginatorModule } from '@angular/material/paginator';
import { MatSort, MatSortModule } from '@angular/material/sort';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { MatTooltipModule } from '@angular/material/tooltip';

import { Transfer } from '@sacco/shared-models';
import { AppState } from '../../models/state.model';
import { deleteTransfer } from '../../state/saving-transfer/transfers.actions';
import { selectAllTransfers } from '../../state/saving-transfer/transfers.selectors';
import { selectAllMembers } from '../../state/members/members.selectors';
import { selectAllSavingTypes } from '../../state/lookups/lookups.selectors';
import { TransferFormComponent } from '../transfer-form/transfer-form.component';
import { GenericDetailDialogComponent, DetailDialogData } from '../generic-detail-dialog/generic-detail-dialog.component';

interface EnrichedTransfer extends Transfer {
  sourceMemberName: string;
  sourceSavingTypeName: string;
  destMemberName: string;
  destSavingTypeName: string;
}

@Component({
  selector: 'app-transfer-list',
  standalone: true,
  imports: [
    CommonModule, FormsModule, MatFormFieldModule, MatInputModule, MatSelectModule,
    MatButtonModule,
    MatIconModule,
    MatTableModule,
    MatPaginatorModule,
    MatSortModule,
    MatDialogModule,
    MatTooltipModule
  ],
  templateUrl: './transfer-list.component.html',
  styleUrls: ['./transfer-list.component.css']
})
export class TransferListComponent implements OnInit, AfterViewInit {

  // Filters
  searchText = '';
  presetId = 'all';
  presets = PERIOD_PRESETS;
  customStartDate = '';
  customEndDate = '';
  
  allTransfers: any[] = [];
  
  getFilterWindow(): PeriodWindow {
    if (this.presetId === 'custom') {
      const from = this.customStartDate ? new Date(this.customStartDate).getTime() : null;
      let to = this.customEndDate ? new Date(this.customEndDate).getTime() : null;
      if (to) {
        to = to + 24 * 60 * 60 * 1000 - 1; 
      }
      return { from, to };
    }
    return periodWindow(this.presetId);
  }

  applyFilters() {
    const w = this.getFilterWindow();
    const txt = this.searchText.toLowerCase().trim();

    const filtered = this.allTransfers.filter(s => {
      const d = s.transferDate || s.createdAt || 0;
      if (w.from != null && d < w.from) return false;
      if (w.to != null && d > w.to) return false;
      if (txt) {
        const str = `${s.sourceMemberName} ${s.targetMemberName} ${s.status} ${s.reference || ''}`.toLowerCase();
        if (!str.includes(txt)) return false;
      }
      return true;
    });

    this.dataSource.data = filtered.sort((a, b) => (b.createdAt || 0) - (a.createdAt || 0));

    if (this.paginator) this.dataSource.paginator = this.paginator;
    if (this.sort) this.dataSource.sort = this.sort;
  }

  onFilterChange() {
    this.applyFilters();
  }

  displayedColumns: string[] = ['sourceMember', 'sourceType', 'destMember', 'destType', 'amount', 'ftp', 'date', 'actions'];
  dataSource = new MatTableDataSource<any>();
  @ViewChild(MatPaginator) paginator!: MatPaginator;
  @ViewChild(MatSort) sort!: MatSort;

  constructor(private store: Store<AppState>, private dialog: MatDialog, private voucherService: VoucherService) { }

  ngOnInit(): void {
    combineLatest([
      this.store.select(selectAllTransfers),
      this.store.select(selectAllMembers),
      this.store.select(selectAllSavingTypes),
    ]).pipe(
      map(([transfers, members, savingTypes]) =>
        (transfers ?? []).map(t => ({
          ...t,
          sourceMemberName: members?.find(m => m.id === t.sourceMemberId)?.fullName ?? 'Unknown',
          sourceSavingTypeName: savingTypes?.find(s => s.id === t.sourceSavingTypeId)?.name ?? 'Unknown',
          destMemberName: members?.find(m => m.id === t.destinationMemberId)?.fullName ?? 'Unknown',
          destSavingTypeName: savingTypes?.find(s => s.id === t.destinationSavingTypeId)?.name ?? 'Unknown',
        }))
      )
    ).subscribe(rows => {
      this.allTransfers = rows;
      this.applyFilters();
    });
  }

  ngAfterViewInit(): void {
    this.dataSource.paginator = this.paginator;
    this.dataSource.sort = this.sort;
  }

  onAdd() {
    this.dialog.open(TransferFormComponent, { width: '90vw', maxWidth: '1000px' });
  }


  onPrintVoucher(row: any) {
    this.voucherService.generateVoucher(row.id, 'TRANSFER').subscribe({
      next: (voucher: any) => {
        this.dialog.open(VoucherDialogComponent, {
          data: voucher,
          width: '800px'
        });
      },
      error: (err: any) => console.error('Failed to load voucher', err)
    });
  }

  onView(row: any) {
    const dialogData: DetailDialogData = {
      title: 'Transfer Info',
      subTitle: `${row.sourceMemberName} → ${row.destMemberName}`,
      icon: 'swap_horiz',
      data: row,
      fields: [
        { key: 'sourceMemberName', label: 'Source Member', type: 'text' },
        { key: 'sourceSavingTypeName', label: 'Source Type', type: 'text' },
        { key: 'destMemberName', label: 'Destination Member', type: 'text' },
        { key: 'destSavingTypeName', label: 'Destination Type', type: 'text' },
        { key: 'amount', label: 'Amount', type: 'currency' },
        { key: 'ftp', label: 'FTP Ref', type: 'text' },
        { key: 'date', label: 'Date', type: 'date' },
        { key: 'remark', label: 'Remark', type: 'text' },
      ]
    };
    this.dialog.open(GenericDetailDialogComponent, { data: dialogData });
  }

  onEdit(row: any) {
    this.dialog.open(TransferFormComponent, { width: '90vw', maxWidth: '1000px', data: { transfer: row as Transfer } });
  }

  onDelete(row: any) {
    if (!row.id) return;
    {
      this.store.dispatch(deleteTransfer({ id: row.id }));
    }
  }
}
