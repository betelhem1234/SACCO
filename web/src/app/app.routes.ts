import { LoanReportComponent } from './components/finance/loan-report/loan-report.component';
import { Routes } from '@angular/router';
import { AuthGuard } from './guards/auth.guard';
import { RoleGuard } from './guards/role.guard';

export const routes: Routes = [
    { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
    {
        path: 'login',
        loadComponent: () => import('./components/login/login.component').then(m => m.LoginComponent)
    },
    {
        path: 'forgot-password',
        loadComponent: () => import('./components/forgot-password/forgot-password.component').then(m => m.ForgotPasswordComponent)
    },
    {
        path: 'reset-password',
        loadComponent: () => import('./components/reset-password/reset-password.component').then(m => m.ResetPasswordComponent)
    },
    {
        path: 'dashboard',
        loadComponent: () => import('./components/dashboard/dashboard.component').then(m => m.DashboardComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'members',
        loadComponent: () => import('./components/member-list/member-list.component').then(m => m.MemberListComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'members/report',
        loadComponent: () => import('./components/member-report/member-report.component').then(m => m.MemberReportComponent),
        canActivate: [AuthGuard]
    },

    {
        path: 'members/exits',
        loadComponent: () => import('./components/member-exit/member-exit-list.component').then(m => m.MemberExitListComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'members/exits/new',
        loadComponent: () => import('./components/member-exit/member-exit-form.component').then(m => m.MemberExitFormComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'members/:id',
        loadComponent: () => import('./components/member-detail/member-detail.component').then(m => m.MemberDetailComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'members/:id/statement',
        loadComponent: () => import('./components/member-statement/member-statement.component').then(m => m.MemberStatementComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'saving',
        loadComponent: () => import('./components/saving-list/saving-list.component').then(m => m.SavingListComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'saving/savings-report',
        loadComponent: () => import('./components/finance/savings-report/savings-report.component').then(m => m.SavingsReportComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'saving/mandatory-tracker-report',
        loadComponent: () => import('./components/finance/mandatory-tracker-report/mandatory-tracker-report.component').then(m => m.MandatoryTrackerReportComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'share-purchase',
        loadComponent: () => import('./components/share-purchase/share-purchase.component').then(m => m.SharePurchaseComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'share-purchase/report',
        loadComponent: () => import('./components/finance/share-purchase-report/share-purchase-report.component').then(m => m.SharePurchaseReportComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'accounts',
        loadComponent: () => import('./components/account-list/account-list.component').then(m => m.AccountListComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'saving-types',
        loadComponent: () => import('./components/saving-type-list/saving-type-list.component').then(m => m.SavingTypeListComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'loan-types',
        loadComponent: () => import('./components/loan-type-list/loan-type-list.component').then(m => m.LoanTypeListComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'withdrawal',
        loadComponent: () => import('./components/withdrawal-list/withdrawal-list.component').then(m => m.WithdrawalListComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'withdrawal/report',
        loadComponent: () => import('./components/finance/withdrawal-report/withdrawal-report.component').then(m => m.WithdrawalReportComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'transfers',
        loadComponent: () => import('./components/transfer/transfer.component').then(m => m.TransferComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'transfers/report',
        loadComponent: () => import('./components/finance/transfer-report/transfer-report.component').then(m => m.TransferReportComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'regions',
        loadComponent: () => import('./components/region-list/region-list.component').then(m => m.RegionListComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'subcities',
        loadComponent: () => import('./components/subcity-list/subcity-list.component').then(m => m.SubcityListComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'educations',
        loadComponent: () => import('./components/education-list/education-list.component').then(m => m.EducationListComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'account-classifications',
        loadComponent: () => import('./components/account-classification-list/account-classification-list.component').then(m => m.AccountClassificationListComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'loans',
        loadComponent: () => import('./components/loan-list/loan-list.component').then(m => m.LoanListComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'loans/requests',
        loadComponent: () => import('./components/loan-request-list/loan-request-list.component').then(m => m.LoanRequestListComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'loans/requests/:id',
        loadComponent: () => import('./components/loan-request-detail/loan-request-detail.component').then(m => m.LoanRequestDetailComponent),
        canActivate: [AuthGuard]
    },

    {
        path: 'loans/report',
        loadComponent: () => import('./components/finance/loan-report/loan-report.component').then(m => m.LoanReportComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'loans/:id',
        loadComponent: () => import('./components/loan-detail/loan-detail.component').then(m => m.LoanDetailComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'assets-expense',
        loadComponent: () => import('./components/assets-expense/assets-expense.component').then(m => m.AssetsExpenseComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'dividends',
        loadComponent: () => import('./components/dividend/dividend.component').then(m => m.DividendComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'finance',
        loadComponent: () => import('./components/finance/finance-dashboard/finance-dashboard.component').then(m => m.FinanceDashboardComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'finance/trial-balance',
        loadComponent: () => import('./components/finance/trial-balance/trial-balance.component').then(m => m.TrialBalanceComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'finance/income-statement',
        loadComponent: () => import('./components/finance/income-statement/income-statement.component').then(m => m.IncomeStatementComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'finance/balance-sheet',
        loadComponent: () => import('./components/finance/balance-sheet/balance-sheet.component').then(m => m.BalanceSheetComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'finance/cash-flow',
        loadComponent: () => import('./components/finance/cash-flow/cash-flow.component').then(m => m.CashFlowComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'finance/general-ledger',
        loadComponent: () => import('./components/finance/general-ledger/general-ledger.component').then(m => m.GeneralLedgerComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'finance/retained-earnings',
        loadComponent: () => import('./components/finance/retained-earnings/retained-earnings.component').then(m => m.RetainedEarningsComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'finance/finance-report',
        loadComponent: () => import('./components/finance/finance-report/finance-report.component').then(m => m.FinanceReportComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'finance/account-ledger/:accountId',
        loadComponent: () => import('./components/finance/account-ledger/account-ledger.component').then(m => m.AccountLedgerComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'user-management',
        loadComponent: () => import('./components/user-management/user-management.component').then(m => m.UserManagementComponent),
        canActivate: [AuthGuard, RoleGuard],
        data: { roles: ['ROLE_SUPER_ADMIN'] }
    },
    {
        path: 'settings',
        loadComponent: () => import('./components/settings/settings.component').then(m => m.SettingsComponent),
        canActivate: [AuthGuard, RoleGuard],
        data: { roles: ['ROLE_SUPER_ADMIN'] }
    },
    {
        path: 'auditor-dashboard',
        loadComponent: () => import('./components/auditor-dashboard/auditor-dashboard.component').then(m => m.AuditorDashboardComponent),
        canActivate: [AuthGuard, RoleGuard],
        data: { roles: ['ROLE_AUDITOR', 'ROLE_SUPER_ADMIN', 'ROLE_MANAGER'] }
    },
    {
        path: 'audit-logs',
        loadComponent: () => import('./components/audit-log-report/audit-log-report.component').then(m => m.AuditLogReportComponent),
        canActivate: [AuthGuard]
    },
    {
        path: 'maker-checker',
        loadComponent: () => import('./components/maker-checker-dashboard/maker-checker-dashboard.component').then(m => m.MakerCheckerDashboardComponent),
        canActivate: [AuthGuard, RoleGuard],
        data: { roles: ['ROLE_AUDITOR', 'ROLE_SUPER_ADMIN', 'ROLE_MANAGER'] }
    },
    {
        path: '**',
        redirectTo: 'dashboard'
    }
];
