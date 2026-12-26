import { Component, inject } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { HttpClient } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { environment } from '../../../environments/environment';
import { extractErrorMessage } from '../../core/utils/format';

@Component({
  standalone: true,
  selector: 'app-register',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <main class="auth-page">
      <section class="auth-card">
        <a class="brand" routerLink="/">
          <span class="brand-mark">S</span> skillora
        </a>

        <div class="auth-head">
          <span class="eyebrow">Your next chapter</span>
          <h1>Create your account</h1>
          <p class="muted">Join Skillora and start learning or teaching today.</p>
        </div>

        <form [formGroup]="form" (ngSubmit)="submit()">
          <div class="form-grid">
            <div class="form-field">
              <label for="firstName">First name</label>
              <input id="firstName" type="text" formControlName="firstName" placeholder="Your first name" />
              @if (form.controls.firstName.touched && form.controls.firstName.invalid) {
                <span class="field-error">First name is required.</span>
              }
            </div>

            <div class="form-field">
              <label for="lastName">Last name</label>
              <input id="lastName" type="text" formControlName="lastName" placeholder="Your last name" />
              @if (form.controls.lastName.touched && form.controls.lastName.invalid) {
                <span class="field-error">Last name is required.</span>
              }
            </div>
          </div>

          <div class="form-field">
            <label for="email">Email address</label>
            <input id="email" type="email" formControlName="email" placeholder="you@example.com" autocomplete="email" />
            @if (form.controls.email.touched && form.controls.email.invalid) {
              <span class="field-error">Enter a valid email address.</span>
            }
          </div>

          <div class="form-field">
            <label for="password">Password</label>
            <input id="password" type="password" formControlName="password" placeholder="At least 8 characters" autocomplete="new-password" />
            @if (form.controls.password.touched && form.controls.password.invalid) {
              <span class="field-error">Password must contain at least 8 characters.</span>
            }
          </div>

          <div class="form-field">
            <label for="role">I want to join as</label>
            <select id="role" formControlName="role">
              <option value="STUDENT">Student</option>
              <option value="TEACHER">Teacher</option>
            </select>
          </div>

          @if (errorMessage) {
            <div class="alert alert-error" style="margin: 2px 0 0;">
              <span>{{ errorMessage }}</span>
            </div>
          }

          @if (successMessage) {
            <div class="alert alert-success" style="margin: 2px 0 0;">
              <span>{{ successMessage }}</span>
              <a routerLink="/login" class="btn btn-success btn-sm">Log in →</a>
            </div>
          }

          <button type="submit" class="btn btn-primary btn-lg" style="width: 100%; margin-top: 4px;" [disabled]="form.invalid || loading">
            {{ loading ? 'Creating account…' : 'Create account' }}
          </button>
        </form>

        <p class="auth-footer">
          Already have an account?
          <a routerLink="/login">Sign in</a>
        </p>
      </section>
    </main>
  `,
  styles: [`
    .auth-page {
      min-height: 100vh;
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 40px;
      background: linear-gradient(155deg, #f4f3ff 0%, #f5f7fb 52%, #eef4ff 100%);
    }
    .auth-card {
      width: 100%;
      max-width: 560px;
      padding: 44px 42px;
      background: #fff;
      border: 1px solid var(--line);
      border-radius: 22px;
      box-shadow: var(--shadow-lg);
    }
    .auth-head {
      margin: 28px 0 24px;
    }
    .auth-head h1 {
      font-size: 30px;
      letter-spacing: -0.7px;
      margin: 8px 0 8px;
    }
    .auth-head p {
      font-size: 15px;
    }
    form {
      display: flex;
      flex-direction: column;
      gap: 17px;
    }
    .auth-footer {
      margin-top: 26px;
      text-align: center;
      color: var(--muted);
      font-size: 14.5px;
    }
    .auth-footer a {
      color: var(--purple);
      font-weight: 700;
    }
    .auth-footer a:hover {
      text-decoration: underline;
    }
  `]
})
export class RegisterComponent {
  private fb = inject(FormBuilder);
  private http = inject(HttpClient);

  loading = false;
  errorMessage = '';
  successMessage = '';

  form = this.fb.nonNullable.group({
    firstName: ['', Validators.required],
    lastName: ['', Validators.required],
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required, Validators.minLength(8)]],
    role: ['STUDENT']
  });

  submit(): void {
    if (this.form.invalid || this.loading) {
      this.form.markAllAsTouched();
      return;
    }

    this.loading = true;
    this.errorMessage = '';
    this.successMessage = '';

    this.http.post(`${environment.apiUrl}/api/v1/auth/register`, this.form.getRawValue()).subscribe({
      next: () => {
        this.loading = false;
        this.successMessage = 'Account created successfully! You can now sign in.';
        this.form.reset({ firstName: '', lastName: '', email: '', password: '', role: 'STUDENT' });
      },
      error: (error: unknown) => {
        this.loading = false;
        this.errorMessage = extractErrorMessage(error, 'Registration failed. Please try again.');
      }
    });
  }
}
