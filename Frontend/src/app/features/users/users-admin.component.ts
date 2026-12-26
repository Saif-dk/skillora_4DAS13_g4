import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { UserService } from '../../core/services/user.service';
import { ToastService } from '../../core/services/toast.service';
import { UserProfile } from '../../core/models/models';
import { extractErrorMessage, formatDate } from '../../core/utils/format';
import { StatusBadgeComponent } from '../../shared/components/status-badge.component';
import { LoadingStateComponent } from '../../shared/components/loading-state.component';
import { EmptyStateComponent } from '../../shared/components/empty-state.component';
import { ConfirmModalComponent } from '../../shared/components/confirm-modal.component';

@Component({
  standalone: true,
  imports: [ReactiveFormsModule, StatusBadgeComponent, LoadingStateComponent, EmptyStateComponent, ConfirmModalComponent],
  template: `
    <section class="page-heading">
      <div>
        <div class="eyebrow">Administration</div>
        <h1>User Management</h1>
        <p>Search, filter, edit roles, activate/deactivate, or remove non-admin accounts.</p>
      </div>
      <div class="heading-actions">
        <button type="button" class="btn btn-outline" (click)="load()">Refresh</button>
      </div>
    </section>

    <div class="toolbar">
      <div class="search-box">
        <span>⌕</span>
        <input type="text" [value]="search()" (input)="search.set($any($event.target).value)" (keyup.enter)="load()" placeholder="Search by name or email…" />
      </div>
      <select [value]="roleFilter()" (change)="roleFilter.set($any($event.target).value); load()">
        <option value="">All roles</option>
        <option value="STUDENT">Student</option>
        <option value="TEACHER">Teacher</option>
        <option value="ADMIN">Admin</option>
      </select>
      <select [value]="statusFilter()" (change)="statusFilter.set($any($event.target).value); load()">
        <option value="">All statuses</option>
        <option value="ACTIVE">Active</option>
        <option value="INACTIVE">Inactive</option>
      </select>
      <button type="button" class="btn btn-outline" (click)="load()">Filter</button>
    </div>

    @if (error()) {
      <div class="alert alert-error"><span>{{ error() }}</span><button type="button" (click)="load()">Retry</button></div>
    }

    @if (loading()) {
      <app-loading-state label="Loading users…" />
    } @else {
      <div class="panel">
        <div class="panel-head">
          <div><div class="eyebrow">Directory</div><h3>Platform Users</h3></div>
          <span class="count-chip">{{ users().length }} user(s)</span>
        </div>

        @if (users().length) {
          <div class="table-wrap">
            <table class="clean-table">
              <thead>
                <tr>
                  <th>User</th>
                  <th>Email</th>
                  <th>Role</th>
                  <th>Status</th>
                  <th>Created</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                @for (u of users(); track u.id) {
                  <tr>
                    <td>
                      <span class="cell-primary">{{ u.firstName }} {{ u.lastName }}</span>
                      <span class="cell-sub mono">{{ u.id }}</span>
                    </td>
                    <td>{{ u.email }}</td>
                    <td><span class="role-pill" [class]="u.role.toLowerCase()">{{ u.role }}</span></td>
                    <td><app-status-badge [status]="u.status" /></td>
                    <td>{{ fmtDate(u.createdAt, false) }}</td>
                    <td>
                      @if (u.role !== 'ADMIN') {
                        <div class="table-actions">
                          <button type="button" class="action-link" (click)="openEdit(u)">Edit</button>
                          @if (u.status === 'ACTIVE') {
                            <button type="button" class="action-link" (click)="toggleStatus(u, false)">Deactivate</button>
                          } @else {
                            <button type="button" class="action-link success" (click)="toggleStatus(u, true)">Activate</button>
                          }
                          <button type="button" class="action-link danger" (click)="pendingDelete.set(u)">Delete</button>
                        </div>
                      } @else {
                        <span class="muted text-sm">Protected</span>
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        } @else {
          <app-empty-state icon="👥" title="No users match" message="Try broadening your search or filters." />
        }
      </div>
    }

    @if (editingUser(); as u) {
      <div class="modal-backdrop" (click)="editingUser.set(null)">
        <div class="modal-card" (click)="$event.stopPropagation()">
          <div class="modal-header">
            <h2>Edit user</h2>
            <button type="button" class="modal-close" (click)="editingUser.set(null)">&times;</button>
          </div>
          <form [formGroup]="editForm" (ngSubmit)="saveEdit()">
            <div class="form-grid">
              <div class="form-field"><label>First name *</label><input type="text" formControlName="firstName" /></div>
              <div class="form-field"><label>Last name *</label><input type="text" formControlName="lastName" /></div>
              <div class="form-field full">
                <label>Role *</label>
                <select formControlName="role">
                  <option value="STUDENT">STUDENT</option>
                  <option value="TEACHER">TEACHER</option>
                </select>
              </div>
            </div>
            <div class="form-actions">
              <button type="button" class="btn btn-outline" (click)="editingUser.set(null)">Cancel</button>
              <button type="submit" class="btn btn-primary" [disabled]="saving() || editForm.invalid">Save Changes</button>
            </div>
          </form>
        </div>
      </div>
    }

    <app-confirm-modal
      [open]="!!pendingDelete()"
      title="Delete user account?"
      [message]="'Start asynchronous deletion for ' + (pendingDelete()?.email || '') + '?'"
      confirmLabel="Delete user"
      [danger]="true"
      (confirmed)="confirmDelete()"
      (cancelled)="pendingDelete.set(null)"
    />
  `
})
export class UsersAdminComponent implements OnInit {
  private userApi = inject(UserService);
  private fb = inject(FormBuilder);
  private toast = inject(ToastService);

  loading = signal(true);
  saving = signal(false);
  error = signal('');
  users = signal<UserProfile[]>([]);
  search = signal('');
  roleFilter = signal('');
  statusFilter = signal('');
  editingUser = signal<UserProfile | null>(null);
  pendingDelete = signal<UserProfile | null>(null);

  readonly fmtDate = formatDate;

  editForm = this.fb.nonNullable.group({
    firstName: ['', Validators.required],
    lastName: ['', Validators.required],
    role: ['STUDENT' as 'STUDENT' | 'TEACHER', Validators.required]
  });

  ngOnInit(): void {
    void this.load();
  }

  async load(): Promise<void> {
    this.loading.set(true);
    this.error.set('');
    try {
      const list = await firstValueFrom(
        this.userApi.listAdmin({
          q: this.search() || undefined,
          role: this.roleFilter() || undefined,
          status: this.statusFilter() || undefined
        })
      );
      this.users.set(list ?? []);
    } catch (err) {
      this.error.set(extractErrorMessage(err, 'Could not load users.'));
    } finally {
      this.loading.set(false);
    }
  }

  openEdit(u: UserProfile): void {
    this.editingUser.set(u);
    this.editForm.patchValue({
      firstName: u.firstName,
      lastName: u.lastName,
      role: u.role === 'TEACHER' ? 'TEACHER' : 'STUDENT'
    });
  }

  async saveEdit(): Promise<void> {
    const u = this.editingUser();
    if (!u || this.editForm.invalid) return;
    this.saving.set(true);
    try {
      await firstValueFrom(this.userApi.updateAdminUser(u.id, this.editForm.getRawValue()));
      this.editingUser.set(null);
      this.toast.success('User updated.');
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not update user.'));
    } finally {
      this.saving.set(false);
    }
  }

  async toggleStatus(u: UserProfile, activate: boolean): Promise<void> {
    try {
      if (activate) {
        await firstValueFrom(this.userApi.activateUser(u.id));
        this.toast.success(`${u.email} activated.`);
      } else {
        await firstValueFrom(this.userApi.deactivateUser(u.id));
        this.toast.success(`${u.email} deactivated.`);
      }
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not update account status.'));
    }
  }

  async confirmDelete(): Promise<void> {
    const u = this.pendingDelete();
    if (!u) return;
    try {
      await firstValueFrom(this.userApi.deleteAdminUser(u.id));
      this.pendingDelete.set(null);
      this.toast.success(`Deletion initiated for ${u.email}.`);
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not delete user.'));
    }
  }
}
