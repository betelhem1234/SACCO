import { Component, Inject, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { SettingsService } from '../../services/settings.service';

export interface VoucherData {
  voucherNumber: string;
  voucherType: string;
  date: number;
  memberName: string;
  memberId: string;
  debitAmount: number;
  creditAmount: number;
  description: string;
  paymentMode: string;
  referenceNo: string;
  preparedBy: string;
}

@Component({
  selector: 'app-voucher-dialog',
  standalone: true,
  imports: [CommonModule, MatButtonModule, MatIconModule],
  templateUrl: './voucher-dialog.component.html',
  styleUrls: ['./voucher-dialog.component.css']
})
export class VoucherDialogComponent {
  settingsService = inject(SettingsService);

  constructor(
    public dialogRef: MatDialogRef<VoucherDialogComponent>,
    @Inject(MAT_DIALOG_DATA) public data: VoucherData
  ) {}

  getCompanyLogo(): string {
    return this.settingsService.settings()['logo_url'] || '';
  }

  getCompanyName(): string {
    return this.settingsService.settings()['company_name'] || 'SACCO System';
  }

  getCompanyAddress(): string {
    return this.settingsService.settings()['company_address'] || '';
  }

  getCompanyPhones(): string {
    const p1 = this.settingsService.settings()['company_phone_1'];
    const p2 = this.settingsService.settings()['company_phone_2'];
    return [p1, p2].filter(p => !!p).join(', ');
  }

  getCompanyEmail(): string {
    return this.settingsService.settings()['company_email'] || '';
  }

  getCompanyWebsite(): string {
    return this.settingsService.settings()['company_website'] || '';
  }

  get amountInWords(): string {
    const amount = this.data.debitAmount > 0 ? this.data.debitAmount : this.data.creditAmount;
    return this.numberToWords(amount) + ' Birr Only';
  }

  printVoucher() {
    window.print();
  }

  // Very basic number to words converter for ETB
  private numberToWords(amount: number): string {
    if (amount === 0) return 'Zero';
    
    const ones = ['', 'One', 'Two', 'Three', 'Four', 'Five', 'Six', 'Seven', 'Eight', 'Nine', 'Ten', 'Eleven', 'Twelve', 'Thirteen', 'Fourteen', 'Fifteen', 'Sixteen', 'Seventeen', 'Eighteen', 'Nineteen'];
    const tens = ['', '', 'Twenty', 'Thirty', 'Forty', 'Fifty', 'Sixty', 'Seventy', 'Eighty', 'Ninety'];
    
    const convertLessThanOneThousand = (n: number): string => {
      if (n === 0) return '';
      if (n < 20) return ones[n];
      if (n < 100) return tens[Math.floor(n / 10)] + (n % 10 !== 0 ? ' ' + ones[n % 10] : '');
      return ones[Math.floor(n / 100)] + ' Hundred' + (n % 100 !== 0 ? ' and ' + convertLessThanOneThousand(n % 100) : '');
    };
    
    let words = '';
    const wholeNumber = Math.floor(amount);
    const decimal = Math.round((amount - wholeNumber) * 100);
    
    if (wholeNumber > 0) {
      if (wholeNumber < 1000) {
        words = convertLessThanOneThousand(wholeNumber);
      } else if (wholeNumber < 1000000) {
        words = convertLessThanOneThousand(Math.floor(wholeNumber / 1000)) + ' Thousand ' + convertLessThanOneThousand(wholeNumber % 1000);
      } else {
        words = convertLessThanOneThousand(Math.floor(wholeNumber / 1000000)) + ' Million ' + convertLessThanOneThousand(Math.floor((wholeNumber % 1000000) / 1000)) + ' Thousand ' + convertLessThanOneThousand(wholeNumber % 1000);
      }
    }
    
    if (decimal > 0) {
      if (words !== '') words += ' and ';
      words += `${decimal}/100`;
    }
    
    return words.trim();
  }
}
