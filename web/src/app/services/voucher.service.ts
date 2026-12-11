import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { VoucherData } from '../components/voucher-dialog/voucher-dialog.component';

@Injectable({ providedIn: 'root' })
export class VoucherService {
  private http = inject(HttpClient);
  private apiUrl = '/sacco/api/vouchers';

  generateVoucher(transactionId: string, type: string): Observable<VoucherData> {
    return this.http.get<VoucherData>(`${this.apiUrl}/generate`, {
      params: { transactionId, type }
    });
  }
}
