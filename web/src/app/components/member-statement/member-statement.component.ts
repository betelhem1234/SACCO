import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute } from '@angular/router';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { SettingsService } from '../../services/settings.service';

@Component({
  selector: 'app-member-statement',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './member-statement.component.html',
  styleUrls: ['./member-statement.component.css']
})
export class MemberStatementComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private http = inject(HttpClient);
  public settingsService = inject(SettingsService);

  memberId: string | null = null;
  statementData: any = null;
  loading = false;
  error = '';

  filterType: 'ALL' | 'SHARES' | 'SAVINGS' | 'LOANS' = 'ALL';
  startDate: string = '';
  endDate: string = '';

  ngOnInit() {
    this.memberId = this.route.snapshot.paramMap.get('id');
    if (this.memberId) {
      this.loadStatement();
    }
  }

  loadStatement() {
    if (!this.memberId) return;
    this.loading = true;
    this.error = '';

    let url = `/sacco/api/members/${this.memberId}/statement?`;
    if (this.startDate) {
      url += `startDate=${new Date(this.startDate).getTime()}&`;
    }
    if (this.endDate) {
      url += `endDate=${new Date(this.endDate).getTime()}&`;
    }

    this.http.get(url).subscribe({
      next: (data) => {
        this.statementData = data;
        this.loading = false;
      },
      error: (err) => {
        this.error = 'Failed to load statement data.';
        this.loading = false;
      }
    });
  }

  printStatement() {
    window.print();
  }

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

  getAlphabetLetter(index: number): string {
    return String.fromCharCode(65 + index); // A, B, C...
  }

  get today(): number {
    return Date.now();
  }
}
