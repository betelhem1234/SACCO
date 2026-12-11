import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { FormBuilder, FormGroup, Validators, ReactiveFormsModule, FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { MatTableModule } from '@angular/material/table';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { Store } from '@ngrx/store';
import { Observable } from 'rxjs';
import { ApiService, RoleItem } from '../../services/api.service';
import { selectUser } from '../../state/auth/auth.selectors';
import { ApprovalLimitService, TransactionTypeInfo, LimitItem, EffectiveLimit } from '../../services/approval-limit.service';

@Component({
  selector: 'app-user-management',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, FormsModule, MatTableModule, MatButtonModule, MatIconModule, MatSnackBarModule],
  templateUrl: './user-management.component.html',
  styleUrls: ['./user-management.component.css']
})
export class UserManagementComponent implements OnInit {
  // Top-level Navigation Tabs
  mainTab: 'USERS' | 'ROLES' | 'PERMISSIONS' | 'LIMITS' = 'USERS';

  displayedColumns: string[] = ['fullName', 'email', 'role', 'status', 'actions'];
  users: any[] = [];
  showAddForm = false;
  editUserId: string | null = null;
  userForm: FormGroup;

  user$: Observable<any>;

  permissions: any[] = [];
  roles: any[] = [];
  selectedRoleId: string | null = null;
  rolePermissionIds = new Set<string>();
  pendingChanges = false;

  // ─── Dynamic Role Management ──────────────────────────────────────────────
  roleColumns: string[] = ['name', 'type', 'description', 'userCount', 'actions'];
  rolesList: RoleItem[] = [];
  roleSearchText = '';
  loadingRoles = false;
  showAddRoleForm = false;
  editRoleId: string | null = null;
  roleForm: FormGroup;

  // ─── Delegation of Authority (DoA) Financial Limits ──────────────────────
  doaActiveTab: 'ROLE' | 'USER' | 'MY_LIMITS' = 'ROLE';
  transactionTypes: TransactionTypeInfo[] = [];
  selectedDoaRoleId: string | null = null;
  selectedDoaUserId: string | null = null;
  selectedDoaUser: any = null;

  roleLimitsMap: { [txType: string]: { maxAmount: number | null; unlimited: boolean } } = {};
  roleLimitsPendingChanges = false;

  userLimits: EffectiveLimit[] = [];
  userLimitsMap: { [txType: string]: { maxAmount: number | null; unlimited: boolean; override: boolean } } = {};
  userLimitsPendingChanges = false;

  myLimits: EffectiveLimit[] = [];
  loadingDoa = false;
  savingDoa = false;

  constructor(private http: HttpClient,
              private snackBar: MatSnackBar,
              private fb: FormBuilder,
              private store: Store,
              private api: ApiService,
              private approvalLimitService: ApprovalLimitService,
              private route: ActivatedRoute,
              private router: Router) {
    this.userForm = this.fb.group({
      fullName: ['', Validators.required],
      email: ['', [Validators.required, Validators.email]],
      username: ['', Validators.required],
      roleType: ['ACCOUNTANT', Validators.required],
      status: ['ACTIVE', Validators.required],
      password: ['', [Validators.required, Validators.minLength(8)]]
    });

    this.roleForm = this.fb.group({
      name: ['', [Validators.required, Validators.pattern(/^[a-zA-Z0-9_]{2,50}$/)]],
      description: ['']
    });

    this.user$ = this.store.select(selectUser);
  }

  ngOnInit() {
    this.route.queryParams.subscribe(params => {
      if (params['tab']) {
        const t = String(params['tab']).toUpperCase();
        if (t === 'ROLES' || t === 'ROLE') this.mainTab = 'ROLES';
        else if (t === 'PERMISSIONS' || t === 'ACL') this.mainTab = 'PERMISSIONS';
        else if (t === 'LIMITS' || t === 'DOA') this.mainTab = 'LIMITS';
        else this.mainTab = 'USERS';
      }
    });

    this.loadRolesList();
    this.loadUsers();
    this.loadAcl();
    this.loadDoa();
  }

  setMainTab(tab: 'USERS' | 'ROLES' | 'PERMISSIONS' | 'LIMITS') {
    this.mainTab = tab;
    this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { tab: tab.toLowerCase() },
      queryParamsHandling: 'merge'
    });
  }

  loadRolesList() {
    this.loadingRoles = true;
    this.api.getRoles().subscribe({
      next: (data) => {
        this.rolesList = data || [];
        this.roles = data || [];
        this.loadingRoles = false;
      },
      error: (err) => {
        this.loadingRoles = false;
        this.snackBar.open('Failed to load roles: ' + (err?.error?.message || err.message), 'Close', { duration: 3000 });
      }
    });
  }

  filteredRoles(): RoleItem[] {
    if (!this.roleSearchText) return this.rolesList;
    const term = this.roleSearchText.toLowerCase();
    return this.rolesList.filter(r =>
      r.name.toLowerCase().includes(term) ||
      (r.description && r.description.toLowerCase().includes(term))
    );
  }

  toggleRoleForm() {
    if (this.showAddRoleForm) {
      this.resetRoleForm();
    } else {
      this.editRoleId = null;
      this.roleForm.reset({ name: '', description: '' });
      this.roleForm.get('name')?.enable();
      this.showAddRoleForm = true;
    }
  }

  resetRoleForm() {
    this.showAddRoleForm = false;
    this.editRoleId = null;
    this.roleForm.reset({ name: '', description: '' });
    this.roleForm.get('name')?.enable();
  }

  editRole(role: RoleItem) {
    this.editRoleId = role.id;
    this.roleForm.patchValue({
      name: role.name,
      description: role.description || ''
    });
    if (role.system) {
      this.roleForm.get('name')?.disable();
    } else {
      this.roleForm.get('name')?.enable();
    }
    this.showAddRoleForm = true;
  }

  saveRole() {
    if (this.roleForm.invalid) return;
    const raw = this.roleForm.getRawValue();
    const nameClean = (raw.name || '').trim().toUpperCase().replace(/\s+/g, '_').replace(/^ROLE_/, '');
    const payload = {
      name: nameClean,
      description: (raw.description || '').trim()
    };

    if (this.editRoleId) {
      this.api.updateRole(this.editRoleId, payload).subscribe({
        next: () => {
          this.snackBar.open('Role updated successfully', 'Close', { duration: 3000 });
          this.resetRoleForm();
          this.loadRolesList();
          this.loadAcl();
        },
        error: (err) => {
          this.snackBar.open(err?.error?.message || 'Failed to update role', 'Close', { duration: 4000 });
        }
      });
    } else {
      this.api.createRole(payload).subscribe({
        next: () => {
          this.snackBar.open('Role created successfully', 'Close', { duration: 3000 });
          this.resetRoleForm();
          this.loadRolesList();
          this.loadAcl();
        },
        error: (err) => {
          this.snackBar.open(err?.error?.message || 'Failed to create role', 'Close', { duration: 4000 });
        }
      });
    }
  }

  deleteRole(role: RoleItem) {
    if (role.system) {
      this.snackBar.open(`System role '${role.name}' is protected and cannot be deleted.`, 'Close', { duration: 4000 });
      return;
    }
    if (role.userCount > 0) {
      this.snackBar.open(`Cannot delete '${role.name}': assigned to ${role.userCount} active user(s). Reassign them first.`, 'Close', { duration: 5000 });
      return;
    }
    {
      this.api.deleteRole(role.id).subscribe({
        next: () => {
          this.snackBar.open(`Role '${role.name}' deleted successfully`, 'Close', { duration: 3000 });
          this.loadRolesList();
          this.loadAcl();
        },
        error: (err) => {
          this.snackBar.open(err?.error?.message || 'Failed to delete role', 'Close', { duration: 5000 });
        }
      });
    }
  }

  openRolePermissions(roleId: string) {
    this.setMainTab('PERMISSIONS');
    this.selectRole(roleId);
  }

  openRoleLimits(roleId: string) {
    this.setMainTab('LIMITS');
    this.doaActiveTab = 'ROLE';
    this.selectDoaRole(roleId);
  }

  toggleForm() {
    if (this.showAddForm) {
      this.resetForm();
    } else {
      this.showAddForm = true;
    }
  }

  loadUsers() {
    this.http.get<any[]>('/sacco/api/users').subscribe({
      next: (data) => this.users = data,
      error: (err) => this.snackBar.open('Failed to load users', 'Close', { duration: 3000 })
    });
  }

  editUser(user: any) {
    this.editUserId = user.id;
    this.userForm.patchValue({
      fullName: user.fullName,
      email: user.email,
      username: user.username,
      roleType: user.role?.name || 'ACCOUNTANT',
      status: user.status || 'ACTIVE',
      password: ''
    });
    // Password is not required when editing
    this.userForm.get('password')?.clearValidators();
    this.userForm.get('password')?.updateValueAndValidity();
    this.showAddForm = true;
  }

  saveUser() {
    if (this.userForm.valid) {
      if (this.editUserId) {
        // Update user
        const updatePayload = { ...this.userForm.value };
        if (!updatePayload.password) delete updatePayload.password;

        this.http.put(`/sacco/api/users/${this.editUserId}`, updatePayload).subscribe({
          next: () => {
            this.snackBar.open('User updated successfully!', 'Close', { duration: 3000 });
            this.resetForm();
          },
          error: () => this.snackBar.open('Failed to update user', 'Close', { duration: 4000 })
        });
      } else {
        // Create user
        this.http.post('/sacco/api/users', this.userForm.value).subscribe({
          next: () => {
            this.snackBar.open('User successfully registered!', 'Close', { duration: 3000 });
            this.resetForm();
          },
          error: (err) => {
            this.snackBar.open('Failed to create user (Check Email/Username uniqueness)', 'Close', { duration: 4000 });
          }
        });
      }
    }
  }

  resetForm() {
    this.showAddForm = false;
    this.editUserId = null;
    this.userForm.reset({ roleType: 'ACCOUNTANT', status: 'ACTIVE' });
    this.userForm.get('password')?.setValidators([Validators.required, Validators.minLength(8)]);
    this.userForm.get('password')?.updateValueAndValidity();
    this.loadUsers();
  }

  deleteUser(id: string) {
    {
      this.http.delete(`/api/users/${id}`).subscribe({
        next: () => {
          this.snackBar.open('User deleted successfully', 'Close', { duration: 3000 });
          this.loadUsers();
        },
        error: () => this.snackBar.open('Error deleting user', 'Close', { duration: 3000 })
      });
    }
  }

  permissionGroups(): { domain: string; items: any[] }[] {
    const groups = new Map<string, any[]>();
    for (const p of this.permissions || []) {
      const domain = (p.name || 'OTHER').split('_')[0];
      if (!groups.has(domain)) groups.set(domain, []);
      groups.get(domain)!.push(p);
    }
    return Array.from(groups.entries()).map(([domain, items]) => ({ domain, items }));
  }

  loadAcl() {
    this.api.getPermissions().subscribe(perms => {
      this.permissions = perms;
    });
    this.api.getAclRoles().subscribe(roles => {
      this.roles = roles;
      if (roles?.length) {
        this.selectedRoleId = roles[0].id;
        this.loadRolePermissions(roles[0].id);
        if (!this.selectedDoaRoleId) {
          this.selectedDoaRoleId = roles[0].id;
          if (this.transactionTypes.length > 0) {
            this.loadDoaRoleLimits(roles[0].id);
          }
        }
      }
    });
  }

  selectRole(roleId: string) {
    if (false) {
      return;
    }
    this.selectedRoleId = roleId;
    this.pendingChanges = false;
    this.loadRolePermissions(roleId);
  }

  loadRolePermissions(roleId: string) {
    this.api.getRolePermissions(roleId).subscribe(ids => {
      this.rolePermissionIds = new Set((ids || []) as string[]);
      this.pendingChanges = false;
    });
  }

  hasPermission(id: string): boolean {
    return this.rolePermissionIds.has(id);
  }

  togglePermission(id: string) {
    if (this.rolePermissionIds.has(id)) {
      this.rolePermissionIds.delete(id);
    } else {
      this.rolePermissionIds.add(id);
    }
    this.rolePermissionIds = new Set(this.rolePermissionIds);
    this.pendingChanges = true;
  }

  saveRolePermissions() {
    if (!this.selectedRoleId) return;
    this.api.setRolePermissions(this.selectedRoleId, Array.from(this.rolePermissionIds)).subscribe({
      next: () => {
        this.pendingChanges = false;
        this.snackBar.open('Role permissions saved', 'Close', { duration: 3000 });
      },
      error: () => this.snackBar.open('Failed to save role permissions', 'Close', { duration: 4000 })
    });
  }

  // ─── DoA Methods ─────────────────────────────────────────────────────────

  loadDoa() {
    this.approvalLimitService.getTransactionTypes().subscribe({
      next: (types) => {
        this.transactionTypes = (types || []).map(t => {
          const typeStr = (t as any).type || t.name;
          let category = t.defaultCategory;
          if (!category) {
            if (typeStr.startsWith('LOAN')) category = 'LOAN';
            else if (typeStr.startsWith('WITHDRAWAL')) category = 'WITHDRAWAL';
            else if (typeStr.startsWith('TRANSFER')) category = 'TRANSFER';
            else if (typeStr.startsWith('EXPENSE')) category = 'EXPENSE';
            else if (typeStr.startsWith('SHARE')) category = 'SHARE';
            else category = 'GENERAL';
          }
          return {
            ...t,
            type: typeStr,
            name: typeStr,
            defaultCategory: category
          };
        });
        if (this.selectedDoaRoleId) {
          this.loadDoaRoleLimits(this.selectedDoaRoleId);
        } else if (this.roles?.length && this.roles[0]?.id) {
          this.selectedDoaRoleId = this.roles[0].id;
          this.loadDoaRoleLimits(this.roles[0].id);
        }
      },
      error: () => {}
    });
    this.loadMyLimits();
  }

  loadMyLimits() {
    this.approvalLimitService.getMyLimits().subscribe({
      next: (limits) => this.myLimits = limits || [],
      error: () => {}
    });
  }

  selectDoaRole(roleId: string) {
    if (false) {
      return;
    }
    this.selectedDoaRoleId = roleId;
    this.roleLimitsPendingChanges = false;
    this.loadDoaRoleLimits(roleId);
  }

  loadDoaRoleLimits(roleId: string) {
    this.loadingDoa = true;
    this.approvalLimitService.getRoleLimits(roleId).subscribe({
      next: (limits) => {
        this.loadingDoa = false;
        const map: { [txType: string]: { maxAmount: number | null; unlimited: boolean } } = {};
        for (const tx of this.transactionTypes) {
          const key = tx.type || tx.name;
          const item = (limits || []).find(l => l.transactionType === key);
          const isUnlim = item ? (item.unlimited ?? item.isUnlimited ?? (item.maxAmount === null || item.maxAmount === undefined)) : true;
          if (item && item.maxAmount !== null && item.maxAmount !== undefined && !isUnlim) {
            map[key] = { maxAmount: item.maxAmount, unlimited: false };
          } else {
            map[key] = { maxAmount: null, unlimited: true };
          }
        }
        this.roleLimitsMap = map;
        this.roleLimitsPendingChanges = false;
      },
      error: () => {
        this.loadingDoa = false;
        this.snackBar.open('Failed to load role limits', 'Close', { duration: 3000 });
      }
    });
  }

  toggleRoleUnlimited(txType: string) {
    if (!txType) return;
    if (!this.roleLimitsMap[txType]) {
      this.roleLimitsMap[txType] = { maxAmount: null, unlimited: true };
    }
    const current = this.roleLimitsMap[txType];
    current.unlimited = !current.unlimited;
    if (current.unlimited) {
      current.maxAmount = null;
    } else if (current.maxAmount === null || current.maxAmount === undefined) {
      current.maxAmount = 500000;
    }
    this.roleLimitsPendingChanges = true;
  }

  onRoleAmountModelChange(txType: string, val: any) {
    if (!txType) return;
    const num = val === '' || val === null || val === undefined ? null : Number(val);
    if (!this.roleLimitsMap[txType]) {
      this.roleLimitsMap[txType] = { maxAmount: num, unlimited: false };
    } else {
      this.roleLimitsMap[txType].maxAmount = num;
      if (num !== null) {
        this.roleLimitsMap[txType].unlimited = false;
      }
    }
    this.roleLimitsPendingChanges = true;
  }

  onRoleAmountChange() {
    this.roleLimitsPendingChanges = true;
  }

  saveRoleDoaLimits() {
    if (!this.selectedDoaRoleId) return;
    this.savingDoa = true;
    const limitItems: LimitItem[] = Object.keys(this.roleLimitsMap).map(txType => ({
      transactionType: txType,
      maxAmount: this.roleLimitsMap[txType].unlimited ? null : this.roleLimitsMap[txType].maxAmount,
      currency: 'ETB',
      active: true
    }));

    this.approvalLimitService.setRoleLimits(this.selectedDoaRoleId, limitItems).subscribe({
      next: () => {
        this.savingDoa = false;
        this.roleLimitsPendingChanges = false;
        this.snackBar.open('Role financial authorization limits saved successfully!', 'Close', { duration: 3000 });
        this.loadMyLimits();
      },
      error: (err) => {
        this.savingDoa = false;
        const msg = err.error?.message || 'Failed to save role limits';
        this.snackBar.open(msg, 'Close', { duration: 4000 });
      }
    });
  }

  selectDoaUser(user: any) {
    if (false) {
      return;
    }
    this.selectedDoaUser = user;
    this.selectedDoaUserId = user.id;
    this.userLimitsPendingChanges = false;
    this.loadDoaUserLimits(user.id);
  }

  loadDoaUserLimits(userId: string) {
    this.loadingDoa = true;
    this.approvalLimitService.getUserLimits(userId).subscribe({
      next: (limits) => {
        this.loadingDoa = false;
        this.userLimits = limits || [];
        const map: { [txType: string]: { maxAmount: number | null; unlimited: boolean; override: boolean } } = {};
        for (const eff of this.userLimits) {
          const isOverride = eff.source === 'USER_OVERRIDE';
          map[eff.transactionType] = {
            maxAmount: eff.maxAmount,
            unlimited: eff.unlimited,
            override: isOverride
          };
        }
        this.userLimitsMap = map;
        this.userLimitsPendingChanges = false;
      },
      error: () => {
        this.loadingDoa = false;
        this.snackBar.open('Failed to load user authorization limits', 'Close', { duration: 3000 });
      }
    });
  }

  toggleUserOverride(txType: string) {
    if (!this.userLimitsMap[txType]) return;
    const current = this.userLimitsMap[txType];
    current.override = !current.override;
    if (!current.override) {
      const eff = this.userLimits.find(l => l.transactionType === txType);
      if (eff) {
        current.maxAmount = eff.maxAmount;
        current.unlimited = eff.unlimited;
      }
    } else {
      if (current.maxAmount === null && !current.unlimited) {
        current.maxAmount = 1000000;
      }
    }
    this.userLimitsPendingChanges = true;
  }

  toggleUserUnlimited(txType: string) {
    if (!this.userLimitsMap[txType]) return;
    const current = this.userLimitsMap[txType];
    current.unlimited = !current.unlimited;
    if (current.unlimited) {
      current.maxAmount = null;
    } else if (current.maxAmount === null || current.maxAmount === undefined) {
      current.maxAmount = 1000000;
    }
    this.userLimitsPendingChanges = true;
  }

  onUserAmountModelChange(txType: string, val: any) {
    if (!txType) return;
    const num = val === '' || val === null || val === undefined ? null : Number(val);
    if (!this.userLimitsMap[txType]) {
      this.userLimitsMap[txType] = { maxAmount: num, unlimited: false, override: true };
    } else {
      this.userLimitsMap[txType].maxAmount = num;
      if (num !== null) {
        this.userLimitsMap[txType].unlimited = false;
      }
    }
    this.userLimitsPendingChanges = true;
  }

  onUserAmountChange() {
    this.userLimitsPendingChanges = true;
  }

  saveUserDoaLimits() {
    if (!this.selectedDoaUserId) return;
    this.savingDoa = true;

    const limitItems: LimitItem[] = [];
    for (const txType of Object.keys(this.userLimitsMap)) {
      const item = this.userLimitsMap[txType];
      if (item.override) {
        limitItems.push({
          transactionType: txType,
          maxAmount: item.unlimited ? null : item.maxAmount,
          currency: 'ETB',
          active: true
        });
      }
    }

    this.approvalLimitService.setUserLimits(this.selectedDoaUserId, limitItems).subscribe({
      next: () => {
        this.savingDoa = false;
        this.userLimitsPendingChanges = false;
        this.snackBar.open('User financial authorization limits saved successfully!', 'Close', { duration: 3000 });
        this.loadDoaUserLimits(this.selectedDoaUserId!);
        this.loadMyLimits();
      },
      error: (err) => {
        this.savingDoa = false;
        const msg = err.error?.message || 'Failed to save user limits';
        this.snackBar.open(msg, 'Close', { duration: 4000 });
      }
    });
  }

  resetUserDoaLimits() {
    if (!this.selectedDoaUserId) return;
    

    this.savingDoa = true;
    this.approvalLimitService.deleteUserLimits(this.selectedDoaUserId).subscribe({
      next: () => {
        this.savingDoa = false;
        this.userLimitsPendingChanges = false;
        this.snackBar.open('User limits reset to role defaults.', 'Close', { duration: 3000 });
        this.loadDoaUserLimits(this.selectedDoaUserId!);
        this.loadMyLimits();
      },
      error: (err) => {
        this.savingDoa = false;
        this.snackBar.open('Failed to reset user limits', 'Close', { duration: 4000 });
      }
    });
  }

  openUserLimits(user: any) {
    this.doaActiveTab = 'USER';
    this.selectDoaUser(user);
    setTimeout(() => {
      const el = document.getElementById('doa-section');
      if (el) el.scrollIntoView({ behavior: 'smooth' });
    }, 100);
  }

  formatLimitDisplay(limit: EffectiveLimit | null | undefined): string {
    if (!limit) return 'None';
    if (limit.unlimited) return 'Unlimited (No Cap)';
    if (limit.maxAmount === null || limit.maxAmount === undefined) return 'Unrestricted';
    return `${Number(limit.maxAmount).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} ${limit.currency || 'ETB'}`;
  }

  getSourceBadgeClass(source: string): string {
    switch (source) {
      case 'SUPER_ADMIN':
        return 'bg-purple-100 text-purple-800 border-purple-300';
      case 'USER_OVERRIDE':
        return 'bg-blue-100 text-blue-800 border-blue-300';
      case 'ROLE_DEFAULT':
        return 'bg-emerald-100 text-emerald-800 border-emerald-300';
      default:
        return 'bg-gray-100 text-gray-700 border-gray-300';
    }
  }

  getSourceDisplayName(source: string): string {
    switch (source) {
      case 'SUPER_ADMIN':
        return 'Super Admin (Uncapped)';
      case 'USER_OVERRIDE':
        return 'Custom Override';
      case 'ROLE_DEFAULT':
        return 'Role Default';
      default:
        return 'System Default';
    }
  }

  getCategoryBadgeClass(category?: string): string {
    switch (category) {
      case 'LOAN': return 'bg-amber-100 text-amber-800 border-amber-300';
      case 'WITHDRAWAL': return 'bg-rose-100 text-rose-800 border-rose-300';
      case 'TRANSFER': return 'bg-sky-100 text-sky-800 border-sky-300';
      case 'EXPENSE': return 'bg-indigo-100 text-indigo-800 border-indigo-300';
      case 'SHARE': return 'bg-emerald-100 text-emerald-800 border-emerald-300';
      default: return 'bg-gray-100 text-gray-800 border-gray-300';
    }
  }
}
