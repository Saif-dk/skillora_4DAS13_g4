
import { CommonModule } from '@angular/common';
import { Component, inject } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  template: `
    <main class="login-page">
      <section class="login-card">
        <a class="brand" routerLink="/">
          <span class="brand-mark">S</span> skillora
        </a>

        <h1>Welcome back</h1>
        <p class="subtitle">Sign in to continue your learning journey.</p>

        <form [formGroup]="form" (ngSubmit)="submit()">
          <label for="email">Email address</label>
          <input
            id="email"
            type="email"
            formControlName="email"
            placeholder="you@example.com"
          />

          <label for="password">Password</label>
          <input
            id="password"
            type="password"
            formControlName="password"
            placeholder="Enter your password"
          />

          <p class="error" *ngIf="errorMessage">{{ errorMessage }}</p>

          <button type="submit" [disabled]="form.invalid || loading">
            {{ loading ? 'Signing in...' : 'Log in' }}
          </button>
        </form>

        <p class="footer">
          Don't have an account?
          <a routerLink="/register">Create one</a>
        </p>
      </section>
    </main>
  `,
  styles: [`
    .login-page {
      min-height: 100vh;
      display: flex;
      align-items: center;
      justify-content: center;
      background: #f7f8fc;
      font-family: Arial, sans-serif;
    }

    .login-card {
      width: 390px;
      padding: 42px;
      background: white;
      border-radius: 18px;
      box-shadow: 0 12px 45px rgba(20, 30, 60, 0.08);
    }

    .brand {
      display: inline-flex;
      align-items: center;
      gap: 9px;
      color: #172033;
      font-size: 23px;
      font-weight: 800;
      text-decoration: none;
      margin-bottom: 35px;
    }

    .brand-mark {
      display: grid;
      place-items: center;
      width: 34px;
      height: 34px;
      border-radius: 10px;
      color: white;
      background: #6558e8;
    }

    h1 {
      margin: 0 0 9px;
      color: #172033;
      font-size: 29px;
    }

    .subtitle {
      color: #788094;
      margin-bottom: 30px;
    }

    label {
      display: block;
      margin: 18px 0 8px;
      color: #30394d;
      font-size: 14px;
      font-weight: 600;
    }

    input {
      box-sizing: border-box;
      width: 100%;
      padding: 13px 14px;
      border: 1px solid #dfe2eb;
      border-radius: 9px;
      font-size: 14px;
      outline: none;
    }

    input:focus {
      border-color: #6558e8;
    }

    button {
      width: 100%;
      margin-top: 25px;
      padding: 14px;
      border: none;
      border-radius: 9px;
      background: #6558e8;
      color: white;
      font-size: 15px;
      font-weight: 700;
      cursor: pointer;
    }

    button:disabled {
      opacity: 0.6;
      cursor: not-allowed;
    }

    .error {
      margin-top: 15px;
      color: #dc3545;
      font-size: 13px;
    }

    .footer {
      margin-top: 25px;
      text-align: center;
      color: #788094;
      font-size: 14px;
    }

    .footer a {
      color: #6558e8;
      font-weight: 600;
      text-decoration: none;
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
    if (this.form.invalid || this.loading) return;

    this.loading = true;
    this.errorMessage = '';

    const { email, password } = this.form.getRawValue();

    try {
      await this.auth.loginWithCredentials(email, password);
      await this.router.navigate(['/app/dashboard']);
    } catch (error: any) {
      console.error('Login failed:', error);

      if (error.status === 400 || error.status === 401) {
        this.errorMessage = 'Invalid email or password.';
      } else if (error.status === 403) {
        this.errorMessage = 'Your account is inactive.';
      } else {
        this.errorMessage =
          error.error?.error_description ||
          error.error?.message ||
          'Login failed. Please try again.';
      }
    } finally {
      this.loading = false;
    }
  }
}
