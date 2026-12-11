import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatNativeDateModule } from '@angular/material/core';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { Store } from '@ngrx/store';
import { AppState } from '../../models/state.model';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { previewDividend, generateDividend } from '../../state/dividend/dividends.actions';
import { selectDividendPreview } from '../../state/dividend/dividends.selectors';
import { DividendPreview } from '@sacco/shared-models';

@Component({
  selector: 'app-dividend-generate-dialog',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, MatButtonModule, MatIconModule, MatFormFieldModule, MatInputModule, MatDatepickerModule, MatNativeDateModule, MatProgressSpinnerModule, MatDialogModule, MatSnackBarModule],
  templateUrl: './dividend-generate-dialog.component.html'
})
export class DividendGenerateDialogComponent implements OnInit {
  private fb = inject(FormBuilder);
  private store = inject(Store<AppState>);
  private snackBar = inject(MatSnackBar);
  private dialogRef = inject(MatDialogRef<DividendGenerateDialogComponent>);

  form = this.fb.group({
    startDate: [null as Date | null],
    endDate: [null as Date | null],
    dividendDate: [null as Date | null],
    remark: [''],
  });

  preview: DividendPreview | null = null;
  loading = false;

  ngOnInit() {
    this.store.select(selectDividendPreview).subscribe(p => {
      this.preview = p;
      this.loading = false;
    });
  }

  get hasDates(): boolean {
    return !!(this.form.value.startDate && this.form.value.endDate);
  }

  onDatesChanged() {
    if (!this.hasDates) return;
    const start = new Date(this.form.value.startDate!);
    const end = new Date(this.form.value.endDate!);
    if (end <= start) {
      this.snackBar.open('End date must be after start date', 'Close', { duration: 4000 });
      return;
    }
    this.loading = true;
    this.preview = null;
    this.store.dispatch(previewDividend({ startDate: start.getTime(), endDate: end.getTime() }));
  }

  dateStamp(d: Date | null | undefined): number | undefined {
    return d ? new Date(d).getTime() : undefined;
  }

  onSubmit() {
    const v = this.form.value;
    const start = v.startDate ? new Date(v.startDate).getTime() : undefined;
    const end = v.endDate ? new Date(v.endDate).getTime() : undefined;
    if (!start || !end) {
      this.snackBar.open('Choose a start and end date', 'Close', { duration: 4000 });
      return;
    }
    this.store.dispatch(generateDividend({
      payload: {
        startDate: start,
        endDate: end,
        dividendDate: this.dateStamp(v.dividendDate) || undefined,
        remark: (v.remark || '').trim() || undefined,
      }
    }));
    this.dialogRef.close();
  }

  onCancel() {
    this.dialogRef.close();
  }

  fmt(n: number | undefined): string {
    return (n ?? 0).toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  }
}