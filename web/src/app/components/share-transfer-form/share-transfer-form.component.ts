import { Component, Inject, OnInit, Optional, inject } from '@angular/core';
import { FormBuilder, FormGroup, Validators, ReactiveFormsModule } from '@angular/forms';
import { CommonModule } from '@angular/common';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatDialogModule, MatDialogRef, MAT_DIALOG_DATA } from '@angular/material/dialog';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { MatTableModule } from '@angular/material/table';
import { Store } from '@ngrx/store';
import { AppState } from '../../models/state.model';
import { selectAllMembers } from '../../state/members/members.selectors';
import { loadMembers } from '../../state/members/members.actions';
import { ApiService } from '../../services/api.service';
import { Member } from '@sacco/shared-models';
import { loadShareTransfers } from '../../state/share-transfer/share-transfers.actions';

interface ShareRow {
  purchase: any;
  unitsToTransfer: number;
  amountToTransfer: number;
  maxUnits: number;
}

@Component({
  selector: 'app-share-transfer-form',
  standalone: true,
  imports: [
    CommonModule, MatFormFieldModule, MatInputModule, MatSelectModule,
    MatButtonModule, MatIconModule, MatDialogModule, ReactiveFormsModule,
    MatSnackBarModule, MatTableModule
  ],
  templateUrl: './share-transfer-form.component.html',
  styleUrls: ['./share-transfer-form.component.css']
})
export class ShareTransferFormComponent implements OnInit {
  form!: FormGroup;
  members: Member[] = [];
  shareRows: ShareRow[] = [];
  loadingShares = false;
  submitting = false;
  displayedColumns = ['date', 'units', 'amount', 'transfer'];

  private api = inject(ApiService);
  private snack = inject(MatSnackBar);

  constructor(
    private store: Store<AppState>,
    private fb: FormBuilder,
    private dialogRef: MatDialogRef<ShareTransferFormComponent>,
    @Optional() @Inject(MAT_DIALOG_DATA) public data: any
  ) {}

  ngOnInit(): void {
    this.store.dispatch(loadMembers());
    this.store.select(selectAllMembers).subscribe(m => this.members = m ?? []);

    this.form = this.fb.group({
      sourceMemberId: [this.data?.memberId ?? '', Validators.required],
      destinationMemberId: ['', Validators.required],
      ftp: ['', Validators.required],
      transferDate: [new Date().toISOString().split('T')[0], Validators.required],
      remark: [''],
    });

    if (this.data?.memberId) {
      this.loadMemberShares(this.data.memberId);
    }

    this.form.get('sourceMemberId')?.valueChanges.subscribe(id => {
      if (id) this.loadMemberShares(id);
      else this.shareRows = [];
    });
  }

  loadMemberShares(memberId: string) {
    this.loadingShares = true;
    this.shareRows = [];
    this.api.getSharesByMember(memberId).subscribe({
      next: (purchases) => {
        this.shareRows = (purchases || []).map((p: any) => ({
          purchase: p,
          unitsToTransfer: 0,
          amountToTransfer: 0,
          maxUnits: p.units ?? 0
        }));
        this.loadingShares = false;
      },
      error: () => { this.loadingShares = false; }
    });
  }

  onUnitsChange(row: ShareRow, value: string) {
    const units = Math.min(parseFloat(value) || 0, row.maxUnits);
    row.unitsToTransfer = units;
    if (row.purchase.units && row.purchase.totalAmount) {
      row.amountToTransfer = (row.purchase.totalAmount / row.purchase.units) * units;
    }
  }

  get totalUnits(): number {
    return this.shareRows.reduce((s, r) => s + (r.unitsToTransfer || 0), 0);
  }

  get totalAmount(): number {
    return this.shareRows.reduce((s, r) => s + (r.amountToTransfer || 0), 0);
  }

  submit() {
    if (this.form.invalid) return;

    const lineItems = this.shareRows
      .filter(r => r.unitsToTransfer > 0)
      .map(r => ({
        sharePurchaseId: r.purchase.id,
        unitsToTransfer: r.unitsToTransfer,
        amountToTransfer: r.amountToTransfer
      }));

    if (lineItems.length === 0) {
      this.snack.open('Please enter units to transfer for at least one share row.', 'Close', { duration: 3000 });
      return;
    }

    const v = this.form.value;
    const payload = {
      sourceMemberId: v.sourceMemberId,
      destinationMemberId: v.destinationMemberId,
      ftp: v.ftp,
      transferDate: new Date(v.transferDate).getTime(),
      remark: v.remark,
      lineItems
    };

    this.submitting = true;
    this.api.addShareTransfer(payload).subscribe({
      next: () => {
        this.store.dispatch(loadShareTransfers());
        this.snack.open('Share transfer recorded successfully.', 'Close', { duration: 5000 });
        this.dialogRef.close(true);
      },
      error: (err: any) => {
        this.snack.open(err.error?.message || 'Transfer failed', 'Close', { duration: 5000 });
        this.submitting = false;
      }
    });
  }

  onCancel() { this.dialogRef.close(); }
}
