import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { UserService } from '../../core/services/user.service';
import { ToastService } from '../../core/services/toast.service';
import { extractErrorMessage, formatDate } from '../../core/utils/format';
import { ConfirmModalComponent } from '../../shared/components/confirm-modal.component';
import { StatusBadgeComponent } from '../../shared/components/status-badge.component';
import { LoadingStateComponent } from '../../shared/components/loading-state.component';

@Component({
  standalone: true,
  imports: [ReactiveFormsModule, ConfirmModalComponent, StatusBadgeComponent, LoadingStateComponent],
  template: `
    <section class="page-heading">
      <div>
        <div class="eyebrow">Account Settings</div>
        <h1>My Profile</h1>
        <p>Manage your personal details, password, and account status.</p>
      </div>
    </section>

    @if (loading()) {
      <app-loading-state label="Loading your profile…" />
    } @else {
      <div class="profile-layout">
        <aside class="profile-hero">
          <div class="profile-avatar-large">{{ initials() }}</div>
          <h2>{{ auth.user()?.firstName }} {{ auth.user()?.lastName }}</h2>
          <p>{{ auth.user()?.email }}</p>
          <div class="flex-row" style="justify-content: center; gap: 8px; flex-wrap: wrap;">
            <span class="role-pill" [class]="(auth.role() || '').toLowerCase()">{{ auth.role() }}</span>
            <app-status-badge [status]="auth.user()?.status || 'ACTIVE'" />
          </div>
          @if (auth.user()?.createdAt) {
            <p class="text-sm muted" style="margin-top: 16px; margin-bottom: 0;">
              Member since {{ fmtDate(auth.user()?.createdAt, false) }}
            </p>
          }
        </aside>

        <div style="display: flex; flex-direction: column; gap: 20px;">
          <form class="form-panel" style="margin-bottom: 0;" [formGroup]="profileForm" (ngSubmit)="saveProfile()">
            <div class="panel-head">
              <div>
                <div class="eyebrow">Personal information</div>
                <h3>Edit profile</h3>
                <p>Email, role, and account status are managed by the platform.</p>
              </div>
            </div>

            <div class="form-grid">
              <div class="form-field">
                <label for="firstName">First name</label>
                <input id="firstName" type="text" formControlName="firstName" />
                @if (profileForm.controls.firstName.touched && profileForm.controls.firstName.invalid) {
                  <span class="field-error">First name is required.</span>
                }
              </div>
              <div class="form-field">
                <label for="lastName">Last name</label>
                <input id="lastName" type="text" formControlName="lastName" />
                @if (profileForm.controls.lastName.touched && profileForm.controls.lastName.invalid) {
                  <span class="field-error">Last name is required.</span>
                }
              </div>
              <div class="form-field full">
                <label>Email address</label>
                <input type="email" [value]="auth.user()?.email || ''" disabled />
              </div>
              <div class="form-field">
                <label>Role</label>
                <input type="text" [value]="auth.role() || ''" disabled />
              </div>
              <div class="form-field">
                <label>Account status</label>
                <input type="text" [value]="auth.user()?.status || 'ACTIVE'" disabled />
              </div>
            </div>

            <div class="form-actions">
              <button type="submit" class="btn btn-primary" [disabled]="savingProfile() || profileForm.invalid">
                {{ savingProfile() ? 'Saving…' : 'Save changes' }}
              </button>
            </div>
          </form>

          <form class="form-panel" style="margin-bottom: 0;" [formGroup]="passwordForm" (ngSubmit)="changePassword()">
            <div class="panel-head">
              <div>
                <div class="eyebrow">Security</div>
                <h3>Change password</h3>
                <p>Enter your current password and choose a new password of at least 8 characters.</p>
              </div>
            </div>

            <div class="form-grid">
              <div class="form-field full">
                <label for="currentPassword">Current password</label>
                <input id="currentPassword" type="password" formControlName="currentPassword" autocomplete="current-password" />
              </div>
              <div class="form-field">
                <label for="newPassword">New password</label>
                <input id="newPassword" type="password" formControlName="newPassword" autocomplete="new-password" />
                @if (passwordForm.controls.newPassword.touched && passwordForm.controls.newPassword.invalid) {
                  <span class="field-error">Minimum 8 characters required.</span>
                }
              </div>
              <div class="form-field">
                <label for="confirmPassword">Confirm new password</label>
                <input id="confirmPassword" type="password" formControlName="confirmPassword" autocomplete="new-password" />
                @if (passwordMismatch()) {
                  <span class="field-error">Passwords do not match.</span>
                }
              </div>
            </div>

            <div class="form-actions">
              <button type="submit" class="btn btn-outline" [disabled]="savingPassword() || passwordForm.invalid || passwordMismatch()">
                {{ savingPassword() ? 'Updating…' : 'Update password' }}
              </button>
            </div>
          </form>
        </div>
      </div>

      <div class="danger-zone">
        <div>
          <b>Delete your account</b>
          <p>Starts asynchronous account deletion across Skillora services. Administrator accounts cannot self-delete.</p>
        </div>
        <button type="button" class="btn btn-danger" [disabled]="auth.role() === 'ADMIN'" (click)="deleteModalOpen.set(true)">
          Request account deletion
        </button>
      </div>
    }

    <app-confirm-modal
      [open]="deleteModalOpen()"
      title="Delete your Skillora account?"
      message="This will mark your account for deletion across all Skillora microservices and sign you out immediately. This action cannot be undone."
      confirmLabel="Yes, delete my account"
      [danger]="true"
      [busy]="deleting()"
      (confirmed)="confirmDeleteAccount()"
      (cancelled)="deleteModalOpen.set(false)"
    />
  `
})
export class ProfileComponent implements OnInit {
  auth = inject(AuthService);
  private userApi = inject(UserService);
  private fb = inject(FormBuilder);
  private toast = inject(ToastService);

  loading = signal(true);
  savingProfile = signal(false);
  savingPassword = signal(false);
  deleting = signal(false);
  deleteModalOpen = signal(false);

  readonly fmtDate = formatDate;

  initials = computed(() => {
    const u = this.auth.user();
    return `${u?.firstName?.[0] ?? 'S'}${u?.lastName?.[0] ?? 'K'}`.toUpperCase();
  });

  profileForm = this.fb.nonNullable.group({
    firstName: ['', Validators.required],
    lastName: ['', Validators.required]
  });

  passwordForm = this.fb.nonNullable.group({
    currentPassword: ['', Validators.required],
    newPassword: ['', [Validators.required, Validators.minLength(8)]],
    confirmPassword: ['', Validators.required]
  });

  passwordMismatch(): boolean {
    const { newPassword, confirmPassword } = this.passwordForm.getRawValue();
    return !!confirmPassword && newPassword !== confirmPassword;
  }

  async ngOnInit(): Promise<void> {
    try {
      await this.auth.refreshProfile();
      this.profileForm.patchValue({
        firstName: this.auth.user()?.firstName ?? '',
        lastName: this.auth.user()?.lastName ?? ''
      });
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not refresh profile.'));
    } finally {
      this.loading.set(false);
    }
  }

  async saveProfile(): Promise<void> {
    if (this.profileForm.invalid) {
      this.profileForm.markAllAsTouched();
      return;
    }
    this.savingProfile.set(true);
    try {
      const updated = await firstValueFrom(this.userApi.updateMe(this.profileForm.getRawValue()));
      this.auth.user.set(updated);
      this.toast.success('Profile updated successfully.');
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not update profile.'));
    } finally {
      this.savingProfile.set(false);
    }
  }

  async changePassword(): Promise<void> {
    if (this.passwordForm.invalid || this.passwordMismatch()) {
      this.passwordForm.markAllAsTouched();
      return;
    }
    this.savingPassword.set(true);
    try {
      const { currentPassword, newPassword } = this.passwordForm.getRawValue();
      await firstValueFrom(this.userApi.changePassword({ currentPassword, newPassword }));
      this.passwordForm.reset();
      this.toast.success('Password updated successfully.');
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not update password.'));
    } finally {
      this.savingPassword.set(false);
    }
  }

  async confirmDeleteAccount(): Promise<void> {
    this.deleting.set(true);
    try {
      await firstValueFrom(this.userApi.deleteMe());
      this.deleteModalOpen.set(false);
      this.toast.info('Account deletion requested.');
      this.auth.logout();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not delete account.'));
    } finally {
      this.deleting.set(false);
    }
  }
}
