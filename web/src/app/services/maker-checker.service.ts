import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

@Injectable({ providedIn: 'root' })
export class MakerCheckerService {
  private http = inject(HttpClient);
  
  getDashboardData(startDate?: string, endDate?: string, makerId?: string, checkerId?: string): Observable<any> {
    let params = new HttpParams();
    if (startDate) params = params.set('startDate', startDate);
    if (endDate) params = params.set('endDate', endDate);
    if (makerId) params = params.set('makerId', makerId);
    if (checkerId) params = params.set('checkerId', checkerId);
    return this.http.get<any>('/sacco/api/maker-checker/dashboard', { params });
  }
}
