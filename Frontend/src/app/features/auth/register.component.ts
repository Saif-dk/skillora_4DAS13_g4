
import { Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { HttpClient } from '@angular/common/http';
import { Router, RouterLink } from '@angular/router';
import { environment } from '../../../environments/environment';

@Component({
  standalone: true,
  selector: 'app-register',
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  template: `
    <div class="register-page">
      <div class="register-card">
        <a class="brand" routerLink="/">
          <span class="brand-mark">S</span> skillora
        </a>

        <div class="heading">
          <span class="eyebrow">YOUR NEXT CHAPTER</span>
          <h1>Create your account</h1>
          <p>Join Skillora and start building your future.</p>
        </div>

        <form [formGroup]="form" (ngSubmit)="submit()">
          <div class="name-fields">
            <div class="field">
              <label>First name</label>
              <input type="text" formControlName="firstName"
                placeholder="Your first name">
              <small *ngIf="form.controls.firstName.touched &&
                form.controls.firstName.invalid">
                First name is required.
              </small>
            </div>

            <div class="field">
              <label>Last name</label>
              <input type="text" formControlName="lastName"
                placeholder="Your last name">
              <small *ngIf="form.controls.lastName.touched &&
                form.controls.lastName.invalid">
                Last name is required.
              </small>
            </div>
          </div>

          <div class="field">
            <label>Email address</label>
            <input type="email" formControlName="email"
              placeholder="you@example.com">
            <small *ngIf="form.controls.email.touched &&
              form.controls.email.invalid">
              Enter a valid email address.
            </small>
          </div>

          <div class="field">
            <label>Password</label>
            <input type="password" formControlName="password"
              placeholder="At least 8 characters">
            <small *ngIf="form.controls.password.touched &&
              form.controls.password.invalid">
              Password must contain at least 8 characters.
            </small>
          </div>

          <div class="field">
            <label>I want to join as</label>
            <select formControlName="role">
              <option value="STUDENT">Student</option>
              <option value="TEACHER">Teacher</option>
            </select>
          </div>

          <p class="error-message" *ngIf="errorMessage">
            {{ errorMessage }}
          </p>

          <p class="success-message" *ngIf="successMessage">
            {{ successMessage }}
          </p>

          <button class="submit-button" type="submit"
            [disabled]="form.invalid || loading">
            {{ loading ? 'Creating account...' : 'Create account' }}
          </button>
        </form>

        <p class="login-link">
          Already have an account?
          <a routerLink="/">Go back and log in</a>
        </p>
      </div>
    </div>
  `,
  styles: [`
    .register-page {
      min-height: 100vh;
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 40px;
      background: #f5f6fb;
      font-family: inherit;
    }

    .register-card {
      width: 100%;
      max-width: 540px;
      padding: 42px;
      background: white;
      border: 1px solid #e8eaf1;
      border-radius: 20px;
      box-shadow: 0 15px 50px rgba(30, 35, 80, .07);
    }

    .brand {
      display: inline-flex;
      align-items: center;
      gap: 9px;
      color: #20234a;
      font-size: 23px;
      font-weight: 750;
      text-decoration: none;
    }

    .brand-mark {
      display: grid;
      place-items: center;
      width: 34px;
      height: 34px;
      color: white;
      background: #5558d9;
      border-radius: 10px;
    }

    .heading { margin: 32px 0 25px; }
    .eyebrow {
      color: #6265d9;
      font-size: 11px;
      font-weight: 700;
      letter-spacing: 1.5px;
    }

    h1 {
      margin: 10px 0;
      color: #20234a;
      font-size: 30px;
    }

    .heading p, .login-link { color: #777b91; }

    form { display: flex; flex-direction: column; gap: 17px; }
    .name-fields { display: grid; grid-template-columns: 1fr 1fr; gap: 15px; }
    .field { display: flex; flex-direction: column; gap: 7px; }

    label { color: #30334f; font-size: 13px; font-weight: 650; }

    input, select {
      width: 100%;
      box-sizing: border-box;
      padding: 13px 14px;
      border: 1px solid #e1e3ed;
      border-radius: 9px;
      outline: none;
      color: #292d4b;
      background: white;
      font: inherit;
    }

    input:focus, select:focus { border-color: #6265d9; }
    small { color: #d04444; font-size: 12px; }

    .submit-button {
      margin-top: 5px;
      padding: 14px;
      border: none;
      border-radius: 9px;
      color: white;
      background: #5558d9;
      font-size: 15px;
      font-weight: 700;
      cursor: pointer;
    }

    .submit-button:disabled { opacity: .6; cursor: not-allowed; }
    .error-message { color: #d04444; font-size: 13px; }
    .success-message { color: #16834a; font-size: 13px; }

    .login-link { margin: 25px 0 0; text-align: center; font-size: 13px; }
    .login-link a { color: #5558d9; font-weight: 700; text-decoration: none; }
  `]
})
export class RegisterComponent {
  private fb = inject(FormBuilder);
  private http = inject(HttpClient);
  private router = inject(Router);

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

    this.http.post(
      `${environment.apiUrl}/api/v1/auth/register`,
      this.form.getRawValue()
    ).subscribe({
      next: () => {
        this.loading = false;
        this.successMessage =
          'Account created successfully! You can now log in.';
        this.form.reset({
          firstName: '',
          lastName: '',
          email: '',
          password: '',
          role: 'STUDENT'
        });
      },
      error: (error) => {
        this.loading = false;
        this.errorMessage =
          error.error?.message ||
          error.error?.error ||
          'Registration failed. Please try again.';
      }
    });
  }
}
