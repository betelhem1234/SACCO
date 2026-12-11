import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router, NavigationEnd, RouterOutlet } from '@angular/router';
import { Store } from '@ngrx/store';
import { filter } from 'rxjs/operators';
import { SidebarComponent } from './components/sidebar/sidebar.component';
import { loadMembers } from './state/members/members.actions';
import { loadSavings } from './state/savings/savings.actions';
import { loadAccounts, loadSavingTypes } from './state/lookups/lookups.actions';
import { selectIsLoggedIn, selectUser } from './state/auth/auth.selectors';
import { logout, loadMe } from './state/auth/auth.actions';
import { selectAllNotifications, selectUnreadCount } from './state/notifications/notifications.selectors';
import { loadNotifications, loadUnreadCount, connectNotifications, markNotificationRead } from './state/notifications/notifications.actions';
import { AppNotification } from '@sacco/shared-models';
import { SettingsService } from './services/settings.service';
import { AuditLogService } from './services/audit-log.service';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, RouterOutlet, SidebarComponent],
  templateUrl: './app.html',
  styleUrls: ['./app.css']
})
export class App implements OnInit {
  private store = inject(Store);
  private router = inject(Router);
  protected settingsService = inject(SettingsService);
  private auditLogService = inject(AuditLogService);

  isLoggedIn$ = this.store.select(selectIsLoggedIn);
  user$ = this.store.select(selectUser);
  notifications$ = this.store.select(selectAllNotifications);
  unreadCount$ = this.store.select(selectUnreadCount);

  sidebarOpen = false;
  bellOpen = false;

  ngOnInit() {
    (window as any).__appNgOnInitCalled = true;
    this.store.dispatch(loadMembers());
    this.store.dispatch(loadSavings());
    this.store.dispatch(loadAccounts({}));
    this.store.dispatch(loadSavingTypes());
    this.settingsService.load();

    if (localStorage.getItem('token')) {
      this.store.dispatch(loadMe());
      this.store.dispatch(loadNotifications());
      this.store.dispatch(loadUnreadCount());
      this.store.dispatch(connectNotifications());
    }

    this.router.events
      .pipe(filter(e => e instanceof NavigationEnd))
      .subscribe(() => {
        this.sidebarOpen = false;
        this.bellOpen = false;
      });

    // Global print audit logging
    window.addEventListener('beforeprint', () => {
      try {
        const url = this.router.url || 'current view';
        this.auditLogService.logPrint('DOCUMENT_PRINT', 'View/Document (' + url + ')');
      } catch (ignored) {}
    });
  }

  toggleSidebar() {
    this.sidebarOpen = !this.sidebarOpen;
  }

  closeSidebar() {
    this.sidebarOpen = false;
  }

  toggleBell() {
    this.bellOpen = !this.bellOpen;
  }

  onNotificationClick(n?: AppNotification) {
    if (!n || !n.id) return;

    this.bellOpen = false;
    const path = this.notificationRoute(n);
    this.router.navigateByUrl(path);
    this.store.dispatch(markNotificationRead({ id: n.id }));
  }

  private notificationRoute(n: AppNotification): string {
    const refType = (n.refType || '').toUpperCase();
    const type = (n.type || '').toUpperCase();

    if (refType.startsWith('SAVING') || type.startsWith('SAVING')) {
      return '/saving';
    }
    if (refType.startsWith('WITHDRAWAL') || type.startsWith('WITHDRAWAL')) {
      return '/withdrawal';
    }
    if (refType.startsWith('LOAN') || type.startsWith('LOAN')) {
      if (type.includes('PENDING') || type.includes('REQUEST') || type.includes('REJECT')) {
        return '/loans/requests';
      }
      if (n.refId && type.includes('APPROVED')) {
        return `/loans/${n.refId}`;
      }
      return '/loans';
    }
    if (refType.startsWith('TRANSFER') || type.startsWith('TRANSFER')) {
      return '/transfers';
    }
    if (refType.includes('SUBSCRIPTION') || type.includes('SUBSCRIPTION')) {
      return '/share-subscription';
    }
    if (refType.includes('SHARE_TRANSFER') || type.includes('SHARE_TRANSFER')) {
      return '/share-transfer';
    }
    if (refType.startsWith('SHARE') || type.startsWith('SHARE')) {
      return '/share-purchase';
    }
    if (refType.startsWith('DIVIDEND') || type.startsWith('DIVIDEND')) {
      return '/dividends';
    }
    if (refType.startsWith('EXPENSE') || refType.startsWith('ASSET') || type.startsWith('EXPENSE')) {
      return '/assets-expense';
    }
    if (refType.startsWith('MEMBER') || type.startsWith('MEMBER')) {
      return n.refId ? `/members/${n.refId}` : '/members';
    }
    return '/dashboard';
  }

  trackNotification(_: number, item: AppNotification): string {
    return item.id || `${item.createdAt}-${item.title}`;
  }

  doLogout() {
    this.store.dispatch(logout());
  }
}
