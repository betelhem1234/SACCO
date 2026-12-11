import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpClient } from '@angular/common/http';
import { MakerCheckerService } from '../../services/maker-checker.service';
import { PERIOD_PRESETS, periodWindow, PeriodPreset } from '../../utils/finance-format';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatTableModule } from '@angular/material/table';
import { MatTabsModule } from '@angular/material/tabs';

@Component({
  selector: 'app-maker-checker-dashboard',
  standalone: true,
  imports: [CommonModule, FormsModule, MatCardModule, MatIconModule, MatTableModule, MatTabsModule],
  templateUrl: './maker-checker-dashboard.component.html'
})
export class MakerCheckerDashboardComponent implements OnInit {
  private service = inject(MakerCheckerService);
  private http = inject(HttpClient);
  
  data: any = null;
  loading = true;
  users: any[] = [];

  // Filters
  presets: PeriodPreset[] = [...PERIOD_PRESETS, { id: 'custom', label: 'Custom range' }];
  presetId: string = 'today';
  customStartDate: string = '';
  customEndDate: string = '';
  
  makerId: string = '';
  checkerId: string = '';

  displayedColumns = ['module', 'description', 'amount', 'makerName', 'requestedAt', 'status'];
  processedColumns = ['module', 'description', 'amount', 'makerName', 'requestedAt', 'checkerName', 'actionAt', 'status'];
  userColumns = ['username', 'fullName', 'count'];

  ngOnInit() {
    this.http.get<any[]>('/sacco/api/users').subscribe(u => {
      this.users = u;
    });
    this.loadData();
  }

  getFilterDates(): { start: string, end: string } {
    if (this.presetId === 'custom') {
      return { start: this.customStartDate, end: this.customEndDate };
    }
    
    const window = periodWindow(this.presetId);
    let start = '';
    let end = '';
    
    // We adjust local to ISO string taking timezone into account
    // since periodWindow returns epoch ms for the exact local day boundaries
    if (window.from) {
      const d = new Date(window.from);
      start = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
    }
    if (window.to) {
      const d = new Date(window.to);
      end = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
    }
    
    return { start, end };
  }

  onPresetChange(newPreset: string) {
    if (newPreset !== 'custom') {
      this.loadData();
    }
  }

  loadData() {
    this.loading = true;
    const dates = this.getFilterDates();

    this.service.getDashboardData(dates.start, dates.end, this.makerId, this.checkerId).subscribe({
      next: (res) => {
        res.pendingTransactions = res.transactions.filter((t: any) => 
          ['PENDING', 'SUBMITTED'].includes((t.status || '').toUpperCase())
        );
        res.processedTransactions = res.transactions.filter((t: any) => 
          !['PENDING', 'SUBMITTED'].includes((t.status || '').toUpperCase())
        );
        this.data = res;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }

  clearFilters() {
    this.presetId = 'today';
    this.customStartDate = '';
    this.customEndDate = '';
    this.makerId = '';
    this.checkerId = '';
    this.loadData();
  }
}
