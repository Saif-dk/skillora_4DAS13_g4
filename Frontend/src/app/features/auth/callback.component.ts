import { Component, OnInit, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';

@Component({
  standalone: true,
  template: `
    <main class="callback-page">
      <div class="callback-card">
        <div class="brand-mark">S</div>
        <div class="spinner"></div>
        <h1>Securing your workspace</h1>
        <p>{{ message() }}</p>
      </div>
    </main>
  `
})
export class CallbackComponent implements OnInit {
  private auth = inject(AuthService);
  private router = inject(Router);
  message = signal('Completing your sign-in…');

  async ngOnInit(): Promise<void> {
    try {
      await this.auth.completeLogin();
      await this.router.navigate(['/app/dashboard']);
    } catch {
      this.message.set('Sign-in could not be completed. Please return and try again.');
    }
  }
}
