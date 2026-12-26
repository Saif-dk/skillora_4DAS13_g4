import { Component, computed, inject, signal } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import {
  LucideAngularModule,
  LayoutDashboard,
  BookOpen,
  GraduationCap,
  Users,
  Wallet,
  RotateCcw,
  FileText,
  MessageSquare,
  LifeBuoy,
  User,
  LogOut,
  Layers,
  Shield
} from 'lucide-angular';
import { AuthService } from '../../core/auth/auth.service';
import { NavItem } from '../../core/models/models';

interface NavGroup {
  label: string;
  items: NavItem[];
}

@Component({
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive, LucideAngularModule],
  template: `
    <div class="app-shell">
      <aside class="sidebar">
        <a class="brand sidebar-brand" routerLink="/app/dashboard">
          <span class="brand-mark">S</span>
          <span>skillora</span>
        </a>

        @for (group of navGroups(); track group.label) {
          <div class="nav-group-label">{{ group.label }}</div>
          <nav class="side-nav">
            @for (item of group.items; track item.route) {
              <a [routerLink]="item.route" routerLinkActive="active" [routerLinkActiveOptions]="{ exact: item.route === '/app/dashboard' }">
                <span class="nav-icon-svg">
                  <lucide-icon [name]="item.icon" [size]="19" [strokeWidth]="2"></lucide-icon>
                </span>
                <span>{{ item.label }}</span>
                @if (item.badge) {
                  <span class="nav-badge" [class.warn]="item.badgeWarn">{{ item.badge }}</span>
                }
              </a>
            }
          </nav>
        }

        <div class="sidebar-bottom">
          @if (auth.role() !== 'ADMIN') {
            <div class="help-card">
              <b>Need a hand?</b>
              <p>Reach out to our support team about courses, classes, or payments.</p>
              <a routerLink="/app/complaints">Open support ticket →</a>
            </div>
          }
          <button type="button" class="profile-mini" routerLink="/app/profile">
            <span class="profile-avatar">{{ initials() }}</span>
            <span class="profile-meta">
              <b>{{ fullName() }}</b>
              <small>{{ auth.role() }}</small>
            </span>
          </button>
        </div>
      </aside>

      <div class="shell-main">
        <header class="topbar">
          <div class="breadcrumb">
            <span>Workspace</span>
            <span>/</span>
            <strong>{{ pageTitle() }}</strong>
          </div>
          <div class="topbar-right">
            <span class="today-label">{{ today }}</span>
            <span class="role-pill" [class]="roleClass()">{{ auth.role() }}</span>
            <button type="button" class="top-avatar" routerLink="/app/profile" title="View profile">{{ initials() }}</button>
            <button type="button" class="logout-button" (click)="logout()">
              <lucide-icon name="log-out" [size]="15"></lucide-icon>
              <span>Sign out</span>
            </button>
          </div>
        </header>

        <main class="workspace-main">
          <router-outlet />
        </main>
      </div>
    </div>
  `
})
export class ShellComponent {
  auth = inject(AuthService);
  private router = inject(Router);
  private currentUrl = signal(this.router.url);

  readonly icons = {
    LayoutDashboard, BookOpen, GraduationCap, Users, Wallet, RotateCcw,
    FileText, MessageSquare, LifeBuoy, User, LogOut, Layers, Shield
  };

  today = new Intl.DateTimeFormat('en-GB', {
    weekday: 'short',
    day: 'numeric',
    month: 'short',
    year: 'numeric'
  }).format(new Date());

  constructor() {
    this.router.events
      .pipe(filter((e): e is NavigationEnd => e instanceof NavigationEnd))
      .subscribe(e => this.currentUrl.set(e.urlAfterRedirects));
  }

  fullName = computed(() => {
    const u = this.auth.user();
    return `${u?.firstName ?? ''} ${u?.lastName ?? ''}`.trim() || u?.email || 'Account';
  });

  initials = computed(() => {
    const u = this.auth.user();
    return `${u?.firstName?.[0] ?? 'S'}${u?.lastName?.[0] ?? 'K'}`.toUpperCase();
  });

  roleClass = computed(() => (this.auth.role() || '').toLowerCase());

  pageTitle = computed(() => {
    const clean = this.currentUrl().split('?')[0];
    const parts = clean.split('/').filter(Boolean);
    const segment = parts[1] || 'dashboard';
    const labels: Record<string, string> = {
      dashboard: 'Dashboard',
      courses: 'Courses',
      classes: 'Classes',
      learning: 'My Learning',
      payments: this.auth.role() === 'ADMIN' ? 'Payments Management' : 'My Payments',
      refunds: 'Refund Requests',
      exams: 'Exams',
      forum: 'Community Forum',
      complaints: this.auth.role() === 'ADMIN' ? 'Complaints Queue' : 'Support & Complaints',
      users: 'User Management',
      profile: 'My Profile'
    };
    return labels[segment] ?? segment.replace(/-/g, ' ').replace(/\b\w/g, c => c.toUpperCase());
  });

  navGroups = computed<NavGroup[]>(() => {
    const role = this.auth.role();

    if (role === 'STUDENT') {
      return [
        {
          label: 'Learning',
          items: [
            { label: 'Dashboard', icon: 'layout-dashboard', route: '/app/dashboard' },
            { label: 'Explore Courses', icon: 'book-open', route: '/app/courses' },
            { label: 'Classes', icon: 'layers', route: '/app/classes' },
            { label: 'My Learning', icon: 'graduation-cap', route: '/app/learning' },
            { label: 'Exams', icon: 'file-text', route: '/app/exams' }
          ]
        },
        {
          label: 'Billing & Community',
          items: [
            { label: 'My Payments', icon: 'wallet', route: '/app/payments' },
            { label: 'Community Forum', icon: 'message-square', route: '/app/forum' },
            { label: 'Support', icon: 'life-buoy', route: '/app/complaints' }
          ]
        },
        {
          label: 'Account',
          items: [
            { label: 'My Profile', icon: 'user', route: '/app/profile' }
          ]
        }
      ];
    }

    if (role === 'TEACHER') {
      return [
        {
          label: 'Teaching',
          items: [
            { label: 'Dashboard', icon: 'layout-dashboard', route: '/app/dashboard' },
            { label: 'Courses', icon: 'book-open', route: '/app/courses' },
            { label: 'Classes & Sessions', icon: 'layers', route: '/app/classes' },
            { label: 'Exams & Questions', icon: 'file-text', route: '/app/exams' }
          ]
        },
        {
          label: 'Community',
          items: [
            { label: 'Community Forum', icon: 'message-square', route: '/app/forum' },
            { label: 'Support Tickets', icon: 'life-buoy', route: '/app/complaints' }
          ]
        },
        {
          label: 'Account',
          items: [
            { label: 'My Profile', icon: 'user', route: '/app/profile' }
          ]
        }
      ];
    }

    return [
      {
        label: 'Overview',
        items: [
          { label: 'Admin Dashboard', icon: 'layout-dashboard', route: '/app/dashboard' },
          { label: 'Users', icon: 'users', route: '/app/users' }
        ]
      },
      {
        label: 'Academic',
        items: [
          { label: 'Courses', icon: 'book-open', route: '/app/courses' },
          { label: 'Classes', icon: 'layers', route: '/app/classes' },
          { label: 'Exams', icon: 'file-text', route: '/app/exams' }
        ]
      },
      {
        label: 'Operations',
        items: [
          { label: 'Payments', icon: 'wallet', route: '/app/payments' },
          { label: 'Refund Requests', icon: 'rotate-ccw', route: '/app/refunds' },
          { label: 'Complaints', icon: 'life-buoy', route: '/app/complaints' },
          { label: 'Community Forum', icon: 'message-square', route: '/app/forum' }
        ]
      },
      {
        label: 'Account',
        items: [
          { label: 'My Profile', icon: 'user', route: '/app/profile' }
        ]
      }
    ];
  });

  logout(): void {
    this.auth.logout();
  }
}
