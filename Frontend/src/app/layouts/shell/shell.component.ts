import { Component, computed, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { NavItem, UserRole } from '../../core/models/models';

@Component({
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <div class="app-shell">
      <aside class="sidebar" [class.sidebar-open]="menuOpen()">
        <a class="brand sidebar-brand" routerLink="/app/dashboard"><span class="brand-mark">S</span>skillora</a>
        <div class="workspace-label">WORKSPACE</div>
        <nav class="side-nav">
          @for (item of navItems(); track item.section) {
            <a [routerLink]="['/app', item.section]" routerLinkActive="active" (click)="menuOpen.set(false)">
              <span class="nav-icon">{{ iconFor(item.icon) }}</span><span>{{ item.label }}</span>
              @if (item.section === 'complaints' && auth.role() === 'ADMIN') { <span class="nav-count">!</span> }
            </a>
          }
        </nav>
        <div class="sidebar-bottom">
          <div class="help-card"><div class="help-spark">✦</div><b>Need a hand?</b><p>We're here to help you keep moving.</p><a [routerLink]="['/app','complaints']">Visit support ↗</a></div>
          <button class="profile-mini" [routerLink]="['/app','profile']">
            <span class="profile-avatar">{{ initials() }}</span>
            <span class="profile-meta"><b>{{ fullName() }}</b><small>{{ auth.role() }}</small></span>
            <span class="profile-more">···</span>
          </button>
        </div>
      </aside>
      <div class="shell-main">
        <header class="topbar">
          <button class="mobile-menu" (click)="toggleMenu()">☰</button>
          <div class="breadcrumb"><span>Workspace</span><b>/</b><strong>{{ pageTitle() }}</strong></div>
          <div class="topbar-right">
            <span class="today-label">{{ today }}</span>
            <button class="icon-button" title="Notifications">♧<i></i></button>
            <button class="top-avatar" [routerLink]="['/app','profile']">{{ initials() }}</button>
            <button class="logout-button" (click)="logout()">Sign out</button>
          </div>
        </header>
        <main class="workspace-main"><router-outlet /></main>
      </div>
    </div>
  `
})
export class ShellComponent {
  toggleMenu(): void {
  this.menuOpen.update(value => !value);
}
  auth = inject(AuthService);
  private router = inject(Router);
  menuOpen = signal(false);
  today = new Intl.DateTimeFormat('en', { weekday: 'short', month: 'short', day: 'numeric' }).format(new Date());
  fullName = computed(() => `${this.auth.user()?.firstName ?? ''} ${this.auth.user()?.lastName ?? ''}`.trim() || 'Your account');
  initials = computed(() => `${this.auth.user()?.firstName?.[0] ?? 'S'}${this.auth.user()?.lastName?.[0] ?? 'K'}`.toUpperCase());
  pageTitle = computed(() => {
    const section = this.router.url.split('/').pop() || 'dashboard';
    return section.replace(/-/g, ' ').replace(/\b\w/g, c => c.toUpperCase());
  });
  navItems = computed<NavItem[]>(() => {
    const role = this.auth.role() as UserRole | null;
    const common: NavItem[] = [
      { label: 'Overview', icon: 'grid', section: 'dashboard' },
      { label: 'Explore courses', icon: 'book', section: 'courses' }
    ];
    if (role === 'STUDENT') return [
      ...common,
      { label: 'My learning', icon: 'graduation', section: 'learning' },
      { label: 'My classes', icon: 'users', section: 'classes' },
      { label: 'Payments', icon: 'wallet', section: 'payments' },
      { label: 'Exams', icon: 'file', section: 'exams' },
      { label: 'Community forum', icon: 'message', section: 'forum' },
      { label: 'Support', icon: 'life', section: 'complaints' },
      { label: 'My profile', icon: 'user', section: 'profile' }
    ];
    if (role === 'TEACHER') return [
      ...common,
      { label: 'My classes', icon: 'users', section: 'classes' },
      { label: 'Exams', icon: 'file', section: 'exams' },
      { label: 'Community forum', icon: 'message', section: 'forum' },
      { label: 'My support tickets', icon: 'life', section: 'complaints' },
      { label: 'My profile', icon: 'user', section: 'profile' }
    ];
    return [
      ...common,
      { label: 'All users', icon: 'users', section: 'users' },
      { label: 'Classes', icon: 'layers', section: 'classes' },
      { label: 'Payments', icon: 'wallet', section: 'payments' },
      { label: 'Refund requests', icon: 'refresh', section: 'refunds' },
      { label: 'Exams', icon: 'file', section: 'exams' },
      { label: 'Forum', icon: 'message', section: 'forum' },
      { label: 'Complaints', icon: 'life', section: 'complaints' },
      { label: 'My profile', icon: 'user', section: 'profile' }
    ];
  });
  iconFor(icon: string): string {
    const icons: Record<string, string> = {grid:'▦',book:'▤',graduation:'⌑',users:'♧',wallet:'◫',file:'▧',message:'◌',life:'♡',user:'◎',layers:'▥',refresh:'↻'};
    return icons[icon] ?? '·';
  }
  logout(): void { this.auth.logout(); }
}
