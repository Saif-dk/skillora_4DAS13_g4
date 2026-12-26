import { Component, inject } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { extractErrorMessage } from '../../core/utils/format';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <main class="auth-page">
      <section class="auth-card">
        <a class="brand" routerLink="/">
          <span class="brand-mark">S</span> skillora
        </a>

        <div class="auth-head">
          <span class="eyebrow">Welcome back</span>
          <h1>Sign in to your account</h1>
          <p class="muted">Continue your courses, classes, and progress.</p>
        </div>

        <form [formGroup]="form" (ngSubmit)="submit()">
          <div class="form-field">
            <label for="email">Email address</label>
            <input id="email" type="email" formControlName="email" placeholder="you@example.com" autocomplete="email" />
            @if (form.controls.email.touched && form.controls.email.invalid) {
              <span class="field-error">Enter a valid email address.</span>
            }
          </div>

          <div class="form-field">
            <label for="password">Password</label>
            <input id="password" type="password" formControlName="password" placeholder="Enter your password" autocomplete="current-password" />
            @if (form.controls.password.touched && form.controls.password.invalid) {
              <span class="field-error">Password is required.</span>
            }
          </div>

          @if (errorMessage) {
            <div class="alert alert-error" style="margin: 4px 0 0;">
              <span>{{ errorMessage }}</span>
            </div>
          }

          <button type="submit" class="btn btn-primary btn-lg" style="width: 100%; margin-top: 6px;" [disabled]="form.invalid || loading">
            {{ loading ? 'Signing in…' : 'Log in' }}
          </button>
        </form>

        <p class="auth-footer">
          Don't have an account?
          <a routerLink="/register">Create one</a>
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
      max-width: 440px;
      padding: 44px 42px;
      background: #fff;
      border: 1px solid var(--line);
      border-radius: 22px;
      box-shadow: var(--shadow-lg);
    }
    .auth-head {
      margin: 28px 0 26px;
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
      gap: 18px;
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
export class LoginComponent {
  private fb = inject(FormBuilder);
  private auth = inject(AuthService);
  private router = inject(Router);

  loading = false;
  errorMessage = '';

  form = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required]
  });

  async submit(): Promise<void> {
    if (this.form.invalid || this.loading) {
      this.form.markAllAsTouched();
      return;
    }

    this.loading = true;
    this.errorMessage = '';
    const { email, password } = this.form.getRawValue();

    try {
      await this.auth.loginWithCredentials(email, password);
      await this.router.navigate(['/app/dashboard']);
    } catch (error: unknown) {
      const status = (error as { status?: number })?.status;
      if (status === 400 || status === 401) {
        this.errorMessage = 'Invalid email or password.';
      } else if (status === 403) {
        this.errorMessage = 'Your account is inactive. Please contact support.';
      } else {
        this.errorMessage = extractErrorMessage(error, 'Login failed. Please try again.');
      }
    } finally {
      this.loading = false;
    }
  }
}
