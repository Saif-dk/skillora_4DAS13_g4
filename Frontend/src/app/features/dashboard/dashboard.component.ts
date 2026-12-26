import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { CourseService } from '../../core/services/course.service';
import { ClassService } from '../../core/services/class.service';
import { PaymentService } from '../../core/services/payment.service';
import { ExamService } from '../../core/services/exam.service';
import { ForumService } from '../../core/services/forum.service';
import { ComplaintService } from '../../core/services/complaint.service';
import { UserService } from '../../core/services/user.service';
import {
  Classroom,
  Complaint,
  ComplaintStats,
  CourseSummary,
  Enrollment,
  Exam,
  ForumPost,
  PaymentRecord,
  RefundRecord,
  UserProfile
} from '../../core/models/models';
import { formatDate, formatMoney } from '../../core/utils/format';
import { StatusBadgeComponent } from '../../shared/components/status-badge.component';
import { LoadingStateComponent } from '../../shared/components/loading-state.component';

@Component({
  standalone: true,
  imports: [RouterLink, StatusBadgeComponent, LoadingStateComponent],
  template: `
    <div class="welcome-banner">
      <div>
        <div class="eyebrow">{{ eyebrow() }}</div>
        <h2>Welcome back, {{ auth.user()?.firstName || 'there' }} <span>✦</span></h2>
        <p>{{ subtitle() }}</p>
      </div>
      <div class="welcome-actions">
        @if (auth.role() === 'STUDENT') {
          <a routerLink="/app/classes" class="btn btn-primary">Browse Classes</a>
          <a routerLink="/app/payments" class="btn btn-outline">My Payments</a>
        } @else if (auth.role() === 'TEACHER') {
          <a routerLink="/app/courses" class="btn btn-primary">Manage Courses</a>
          <a routerLink="/app/exams" class="btn btn-outline">Manage Exams</a>
        } @else {
          <a routerLink="/app/payments" class="btn btn-primary">Review Payments</a>
          <a routerLink="/app/users" class="btn btn-outline">Manage Users</a>
        }
      </div>
    </div>

    @if (warnings().length) {
      <div class="info-banner warning">
        <div>
          <b>Some dashboard sections could not be loaded</b>
          <p>{{ warnings().join(' · ') }}</p>
        </div>
      </div>
    }

    @if (loading()) {
      <app-loading-state label="Loading your live dashboard…" />
    }

    <!-- ==================== STUDENT DASHBOARD ==================== -->
    @if (!loading() && auth.role() === 'STUDENT') {
      <div class="stat-grid">
        <article class="stat-card">
          <div class="stat-top">
            <span class="stat-label">Enrolled Classes</span>
            <span class="stat-icon mint">🎓</span>
          </div>
          <div class="stat-value">{{ activeEnrollments().length }}</div>
          <div class="stat-foot">{{ pendingEnrollments().length }} pending payment</div>
        </article>

        <article class="stat-card">
          <div class="stat-top">
            <span class="stat-label">Pending Payments</span>
            <span class="stat-icon butter">⏳</span>
          </div>
          <div class="stat-value">{{ pendingPayments().length }}</div>
          <div class="stat-foot">
            <a routerLink="/app/payments" class="text-link" style="font-size: 13px;">Open My Payments →</a>
          </div>
        </article>

        <article class="stat-card">
          <div class="stat-top">
            <span class="stat-label">Completed Payments</span>
            <span class="stat-icon lavender">💳</span>
          </div>
          <div class="stat-value">{{ completedPayments().length }}</div>
          <div class="stat-foot">{{ totalPaidLabel() }}</div>
        </article>

        <article class="stat-card">
          <div class="stat-top">
            <span class="stat-label">Upcoming Exams</span>
            <span class="stat-icon sky">📝</span>
          </div>
          <div class="stat-value">{{ upcomingExams().length }}</div>
          <div class="stat-foot">{{ exams().length }} published / visible</div>
        </article>
      </div>

      <div class="dashboard-grid">
        <article class="panel">
          <div class="panel-head">
            <div>
              <div class="eyebrow">My learning</div>
              <h3>Enrolled Classes</h3>
            </div>
            <a routerLink="/app/learning" class="text-link" style="font-size: 14px;">View all →</a>
          </div>
          <div class="mini-list">
            @for (e of enrollments().slice(0, 5); track e.id) {
              <div class="mini-row">
                <div>
                  <b>{{ className(e.classroomId) }}</b>
                  <small>Enrollment #{{ e.id }} · {{ fmtDate(e.enrolledAt, false) }}</small>
                </div>
                <div class="flex-row">
                  <app-status-badge [status]="e.status" />
                  @if (e.status === 'PENDING_PAYMENT') {
                    <a [routerLink]="['/app/payments']" [queryParams]="{ enrollmentId: e.id }" class="btn btn-primary btn-sm">Pay</a>
                  }
                </div>
              </div>
            } @empty {
              <p class="muted" style="padding: 14px 0;">You are not enrolled in any classes yet. <a routerLink="/app/classes" class="text-link">Browse classes →</a></p>
            }
          </div>
        </article>

        <article class="panel">
          <div class="panel-head">
            <div>
              <div class="eyebrow">Billing</div>
              <h3>Recent Payments</h3>
            </div>
            <a routerLink="/app/payments" class="text-link" style="font-size: 14px;">My Payments →</a>
          </div>
          <div class="mini-list">
            @for (p of payments().slice(0, 5); track p.id) {
              <div class="mini-row">
                <div>
                  <b>{{ p.courseTitle || ('Course #' + p.courseId) }}</b>
                  <small>{{ fmtMoney(p.amount, p.currency) }} · {{ fmtDate(p.createdAt, false) }}</small>
                </div>
                <div class="flex-row">
                  <app-status-badge [status]="p.status" />
                  <a [routerLink]="['/app/payments', p.id]" class="action-link">View</a>
                </div>
              </div>
            } @empty {
              <p class="muted" style="padding: 14px 0;">No payment requests submitted yet.</p>
            }
          </div>
        </article>
      </div>

      <div class="dashboard-grid equal">
        <article class="panel">
          <div class="panel-head">
            <div>
              <div class="eyebrow">Catalog</div>
              <h3>Available Courses</h3>
            </div>
            <a routerLink="/app/courses" class="text-link" style="font-size: 14px;">Explore all →</a>
          </div>
          <div class="mini-list">
            @for (c of courses().slice(0, 5); track c.id) {
              <div class="mini-row">
                <div>
                  <b>{{ c.title }}</b>
                  <small>{{ c.category || 'General' }} · {{ c.level || 'All levels' }}</small>
                </div>
                <div class="flex-row">
                  <span style="font-weight: 700; font-size: 14px;">{{ c.price != null ? c.price.toFixed(2) : 'Free' }}</span>
                  <a [routerLink]="['/app/courses', c.id]" class="action-link">Open</a>
                </div>
              </div>
            } @empty {
              <p class="muted" style="padding: 14px 0;">No published courses available right now.</p>
            }
          </div>
        </article>

        <article class="panel">
          <div class="panel-head">
            <div>
              <div class="eyebrow">Assessments</div>
              <h3>Upcoming Exams</h3>
            </div>
            <a routerLink="/app/exams" class="text-link" style="font-size: 14px;">View all →</a>
          </div>
          <div class="mini-list">
            @for (ex of upcomingExams().slice(0, 4); track ex.id) {
              <div class="mini-row">
                <div>
                  <b>{{ ex.titre }}</b>
                  <small>{{ fmtDate(ex.dateExamen) }} · {{ ex.duree }} min</small>
                </div>
                <a [routerLink]="['/app/exams', ex.id]" class="action-link">Details</a>
              </div>
            } @empty {
              <p class="muted" style="padding: 14px 0;">No upcoming exams scheduled.</p>
            }
          </div>
        </article>
      </div>

      <div class="dashboard-grid equal">
        <article class="panel">
          <div class="panel-head">
            <div>
              <div class="eyebrow">Recent activity</div>
              <h3>Community Discussions</h3>
            </div>
            <a routerLink="/app/forum" class="text-link" style="font-size: 14px;">Open forum →</a>
          </div>
          <div class="mini-list">
            @for (post of posts().slice(0, 4); track post.id) {
              <div class="mini-row">
                <div style="min-width: 0;">
                  <b class="truncate">{{ post.title }}</b>
                  <small>{{ post.categoryName || 'Forum' }} · {{ post.commentCount }} comments · {{ fmtDate(post.createdAt, false) }}</small>
                </div>
                <a [routerLink]="['/app/forum', post.id]" class="action-link">Read</a>
              </div>
            } @empty {
              <p class="muted" style="padding: 14px 0;">No forum posts yet.</p>
            }
          </div>
        </article>

        <article class="panel">
          <div class="panel-head">
            <div>
              <div class="eyebrow">Quick actions</div>
              <h3>Shortcuts</h3>
            </div>
          </div>
          <div class="quick-grid">
            <a routerLink="/app/courses" class="quick-card">
              <span class="stat-icon lavender">📚</span>
              <div><b>Explore Courses</b><small>Discover published content</small></div>
            </a>
            <a routerLink="/app/classes" class="quick-card">
              <span class="stat-icon mint">👥</span>
              <div><b>Join a Class</b><small>Enroll & start learning</small></div>
            </a>
            <a routerLink="/app/complaints" class="quick-card">
              <span class="stat-icon peach">🛟</span>
              <div><b>Support Tickets</b><small>{{ complaints().length }} ticket(s)</small></div>
            </a>
            <a routerLink="/app/profile" class="quick-card">
              <span class="stat-icon sky">👤</span>
              <div><b>My Profile</b><small>Update details & password</small></div>
            </a>
          </div>
        </article>
      </div>
    }

    <!-- ==================== TEACHER DASHBOARD ==================== -->
    @if (!loading() && auth.role() === 'TEACHER') {
      <div class="stat-grid">
        <article class="stat-card">
          <div class="stat-top"><span class="stat-label">Courses</span><span class="stat-icon lavender">📚</span></div>
          <div class="stat-value">{{ coursesTotal() }}</div>
          <div class="stat-foot">{{ publishedCoursesCount() }} published</div>
        </article>
        <article class="stat-card">
          <div class="stat-top"><span class="stat-label">My Classes</span><span class="stat-icon mint">👥</span></div>
          <div class="stat-value">{{ classes().length }}</div>
          <div class="stat-foot">Active teaching groups</div>
        </article>
        <article class="stat-card">
          <div class="stat-top"><span class="stat-label">Exams</span><span class="stat-icon sky">📝</span></div>
          <div class="stat-value">{{ exams().length }}</div>
          <div class="stat-foot">{{ publishedExamsCount() }} published</div>
        </article>
        <article class="stat-card">
          <div class="stat-top"><span class="stat-label">Forum Discussions</span><span class="stat-icon peach">💬</span></div>
          <div class="stat-value">{{ postsTotal() }}</div>
          <div class="stat-foot">Active community posts</div>
        </article>
      </div>

      <div class="dashboard-grid equal">
        <article class="panel">
          <div class="panel-head">
            <div><div class="eyebrow">Catalog</div><h3>Recent Courses</h3></div>
            <a routerLink="/app/courses" class="text-link" style="font-size: 14px;">Manage →</a>
          </div>
          <div class="mini-list">
            @for (c of courses().slice(0, 5); track c.id) {
              <div class="mini-row">
                <div><b>{{ c.title }}</b><small>{{ c.category || 'General' }} · {{ c.level || '—' }}</small></div>
                <div class="flex-row"><app-status-badge [status]="c.status" /><a [routerLink]="['/app/courses', c.id]" class="action-link">Open</a></div>
              </div>
            } @empty {
              <p class="muted" style="padding: 14px 0;">No courses yet. Create your first course in the Courses section.</p>
            }
          </div>
        </article>

        <article class="panel">
          <div class="panel-head">
            <div><div class="eyebrow">Teaching</div><h3>Classes & Sessions</h3></div>
            <a routerLink="/app/classes" class="text-link" style="font-size: 14px;">Manage →</a>
          </div>
          <div class="mini-list">
            @for (cl of classes().slice(0, 5); track cl.id) {
              <div class="mini-row">
                <div><b>{{ cl.name }}</b><small>Course #{{ cl.courseId }} · Capacity {{ cl.capacity }}</small></div>
                <div class="flex-row"><app-status-badge [status]="cl.status" /><a [routerLink]="['/app/classes', cl.id]" class="action-link">Open</a></div>
              </div>
            } @empty {
              <p class="muted" style="padding: 14px 0;">No classes assigned yet.</p>
            }
          </div>
        </article>
      </div>

      <div class="dashboard-grid equal">
        <article class="panel">
          <div class="panel-head">
            <div><div class="eyebrow">Assessments</div><h3>Exams</h3></div>
            <a routerLink="/app/exams" class="text-link" style="font-size: 14px;">Manage →</a>
          </div>
          <div class="mini-list">
            @for (ex of exams().slice(0, 5); track ex.id) {
              <div class="mini-row">
                <div><b>{{ ex.titre }}</b><small>{{ fmtDate(ex.dateExamen) }} · {{ ex.noteTotale }} pts</small></div>
                <div class="flex-row"><app-status-badge [status]="ex.statut" /><a [routerLink]="['/app/exams', ex.id]" class="action-link">Manage</a></div>
              </div>
            } @empty {
              <p class="muted" style="padding: 14px 0;">No exams created yet.</p>
            }
          </div>
        </article>

        <article class="panel">
          <div class="panel-head">
            <div><div class="eyebrow">Support</div><h3>Recent Tickets</h3></div>
            <a routerLink="/app/complaints" class="text-link" style="font-size: 14px;">Open support →</a>
          </div>
          <div class="mini-list">
            @for (t of complaints().slice(0, 4); track t.id) {
              <div class="mini-row">
                <div><b>{{ t.subject }}</b><small>{{ t.reference }} · {{ fmtDate(t.createdAt, false) }}</small></div>
                <app-status-badge [status]="t.status" />
              </div>
            } @empty {
              <p class="muted" style="padding: 14px 0;">No support tickets submitted.</p>
            }
          </div>
        </article>
      </div>
    }

    <!-- ==================== ADMIN DASHBOARD ==================== -->
    @if (!loading() && auth.role() === 'ADMIN') {
      <div class="stat-grid">
        <article class="stat-card">
          <div class="stat-top"><span class="stat-label">Platform Users</span><span class="stat-icon lavender">👥</span></div>
          <div class="stat-value">{{ users().length }}</div>
          <div class="stat-foot">{{ activeUsersCount() }} active accounts</div>
        </article>
        <article class="stat-card">
          <div class="stat-top"><span class="stat-label">Pending Payments</span><span class="stat-icon butter">💳</span></div>
          <div class="stat-value">{{ adminPendingPaymentsTotal() }}</div>
          <div class="stat-foot"><a routerLink="/app/payments" class="text-link" style="font-size: 13px;">Review queue →</a></div>
        </article>
        <article class="stat-card">
          <div class="stat-top"><span class="stat-label">Refund Requests</span><span class="stat-icon peach">↩️</span></div>
          <div class="stat-value">{{ adminPendingRefundsTotal() }}</div>
          <div class="stat-foot"><a routerLink="/app/refunds" class="text-link" style="font-size: 13px;">Manage refunds →</a></div>
        </article>
        <article class="stat-card">
          <div class="stat-top"><span class="stat-label">Open Complaints</span><span class="stat-icon rose">🛟</span></div>
          <div class="stat-value">{{ complaintStats()?.byStatus?.['OPEN'] ?? 0 }}</div>
          <div class="stat-foot">{{ complaintStats()?.total ?? complaints().length }} total tickets</div>
        </article>
      </div>

      <div class="dashboard-grid equal">
        <article class="panel">
          <div class="panel-head">
            <div><div class="eyebrow">Action required</div><h3>Pending Payment Approvals</h3></div>
            <a routerLink="/app/payments" class="text-link" style="font-size: 14px;">All payments →</a>
          </div>
          <div class="mini-list">
            @for (p of pendingPayments().slice(0, 5); track p.id) {
              <div class="mini-row">
                <div>
                  <b>#{{ p.id }} · {{ p.courseTitle || ('Course #' + p.courseId) }}</b>
                  <small>{{ fmtMoney(p.amount, p.currency) }} · {{ p.paymentMethod }} · {{ fmtDate(p.createdAt, false) }}</small>
                </div>
                <a [routerLink]="['/app/payments', p.id]" class="btn btn-primary btn-sm">Review</a>
              </div>
            } @empty {
              <p class="muted" style="padding: 14px 0;">All payment requests are reviewed. Nothing pending.</p>
            }
          </div>
        </article>

        <article class="panel">
          <div class="panel-head">
            <div><div class="eyebrow">Refund queue</div><h3>Requested Refunds</h3></div>
            <a routerLink="/app/refunds" class="text-link" style="font-size: 14px;">All refunds →</a>
          </div>
          <div class="mini-list">
            @for (r of refunds().slice(0, 5); track r.id) {
              <div class="mini-row">
                <div>
                  <b>Refund #{{ r.id }} · Payment #{{ r.paymentId }}</b>
                  <small>{{ r.reason }}</small>
                </div>
                <app-status-badge [status]="r.status" />
              </div>
            } @empty {
              <p class="muted" style="padding: 14px 0;">No pending refund requests.</p>
            }
          </div>
        </article>
      </div>

      <div class="dashboard-grid equal">
        <article class="panel">
          <div class="panel-head">
            <div><div class="eyebrow">Support center</div><h3>Open Complaints</h3></div>
            <a routerLink="/app/complaints" class="text-link" style="font-size: 14px;">Manage queue →</a>
          </div>
          <div class="mini-list">
            @for (c of complaints().slice(0, 5); track c.id) {
              <div class="mini-row">
                <div>
                  <b>{{ c.subject }}</b>
                  <small>{{ c.reference }} · {{ c.category }}</small>
                </div>
                <a [routerLink]="['/app/complaints', c.id]" class="action-link">Open</a>
              </div>
            } @empty {
              <p class="muted" style="padding: 14px 0;">No open complaints right now.</p>
            }
          </div>
        </article>

        <article class="panel">
          <div class="panel-head">
            <div><div class="eyebrow">Platform catalog</div><h3>Courses & Classes</h3></div>
          </div>
          <div class="summary-box" style="margin-bottom: 14px;">
            <div class="summary-item"><small>Total Courses</small><b>{{ coursesTotal() }}</b></div>
            <div class="summary-item"><small>Total Classes</small><b>{{ classes().length }}</b></div>
            <div class="summary-item"><small>Total Exams</small><b>{{ exams().length }}</b></div>
            <div class="summary-item"><small>Forum Posts</small><b>{{ postsTotal() }}</b></div>
          </div>
          <div class="flex-row flex-wrap">
            <a routerLink="/app/users" class="btn btn-outline btn-sm">Users Directory</a>
            <a routerLink="/app/courses" class="btn btn-outline btn-sm">Courses</a>
            <a routerLink="/app/classes" class="btn btn-outline btn-sm">Classes</a>
            <a routerLink="/app/forum" class="btn btn-outline btn-sm">Forum Moderation</a>
          </div>
        </article>
      </div>
    }
  `
})
export class DashboardComponent implements OnInit {
  auth = inject(AuthService);
  private courseApi = inject(CourseService);
  private classApi = inject(ClassService);
  private paymentApi = inject(PaymentService);
  private examApi = inject(ExamService);
  private forumApi = inject(ForumService);
  private complaintApi = inject(ComplaintService);
  private userApi = inject(UserService);

  loading = signal(true);
  warnings = signal<string[]>([]);

  courses = signal<CourseSummary[]>([]);
  coursesTotal = signal(0);
  classes = signal<Classroom[]>([]);
  enrollments = signal<Enrollment[]>([]);
  payments = signal<PaymentRecord[]>([]);
  exams = signal<Exam[]>([]);
  posts = signal<ForumPost[]>([]);
  postsTotal = signal(0);
  complaints = signal<Complaint[]>([]);
  complaintStats = signal<ComplaintStats | null>(null);
  users = signal<UserProfile[]>([]);
  refunds = signal<RefundRecord[]>([]);
  adminPendingPaymentsTotal = signal(0);
  adminPendingRefundsTotal = signal(0);

  readonly fmtDate = formatDate;
  readonly fmtMoney = formatMoney;

  eyebrow = computed(() => {
    const r = this.auth.role();
    if (r === 'ADMIN') return 'Administrator Workspace';
    if (r === 'TEACHER') return 'Instructor Workspace';
    return 'Student Workspace';
  });

  subtitle = computed(() => {
    const r = this.auth.role();
    if (r === 'ADMIN') return 'Monitor users, approve payment requests, resolve complaints, and manage platform operations.';
    if (r === 'TEACHER') return 'Create courses, organize classes and sessions, and build assessments for your students.';
    return 'Track your enrollments, complete pending payments, prepare for exams, and learn with your peers.';
  });

  activeEnrollments = computed(() => this.enrollments().filter(e => e.status === 'ACTIVE'));
  pendingEnrollments = computed(() => this.enrollments().filter(e => e.status === 'PENDING_PAYMENT'));
  pendingPayments = computed(() => this.payments().filter(p => p.status === 'PENDING'));
  completedPayments = computed(() => this.payments().filter(p => p.status === 'SUCCESS' || p.status === 'PARTIALLY_REFUNDED'));

  totalPaidLabel = computed(() => {
    const done = this.completedPayments();
    if (!done.length) return 'No completed payments yet';
    const currency = done[0].currency || 'EUR';
    const sum = done.reduce((acc, p) => acc + Number(p.amount || 0), 0);
    return `${formatMoney(sum, currency)} total paid`;
  });

  upcomingExams = computed(() => {
    const now = Date.now();
    return this.exams()
      .filter(e => new Date(e.dateExamen).getTime() >= now - 86400000)
      .sort((a, b) => new Date(a.dateExamen).getTime() - new Date(b.dateExamen).getTime());
  });

  publishedCoursesCount = computed(() => this.courses().filter(c => c.status === 'PUBLISHED').length);
  publishedExamsCount = computed(() => this.exams().filter(e => e.statut === 'PUBLIE').length);
  activeUsersCount = computed(() => this.users().filter(u => u.status === 'ACTIVE').length);

  className(classId: number): string {
    return this.classes().find(c => c.id === classId)?.name || `Class #${classId}`;
  }

  async ngOnInit(): Promise<void> {
    this.loading.set(true);
    const warns: string[] = [];
    const role = this.auth.role();
    const userId = this.auth.user()?.id;

    try {
      if (role === 'STUDENT') {
        const [coursesR, classesR, enrollR, payR, examsR, forumR, compR] = await Promise.allSettled([
          firstValueFrom(this.courseApi.list({ status: 'PUBLISHED', page: 0, size: 6 })),
          firstValueFrom(this.classApi.list()),
          userId ? firstValueFrom(this.classApi.getStudentEnrollments(userId)) : Promise.resolve([]),
          firstValueFrom(this.paymentApi.getMyPayments(0, 20)),
          firstValueFrom(this.examApi.list()),
          firstValueFrom(this.forumApi.listPosts({ page: 0, size: 5 })),
          firstValueFrom(this.complaintApi.listMine())
        ]);
        if (coursesR.status === 'fulfilled') { this.courses.set(coursesR.value.content ?? []); this.coursesTotal.set(coursesR.value.totalElements ?? 0); } else warns.push('Courses');
        if (classesR.status === 'fulfilled') this.classes.set(classesR.value ?? []); else warns.push('Classes');
        if (enrollR.status === 'fulfilled') this.enrollments.set(enrollR.value ?? []); else warns.push('Enrollments');
        if (payR.status === 'fulfilled') this.payments.set(payR.value.content ?? []); else warns.push('Payments');
        if (examsR.status === 'fulfilled') this.exams.set(examsR.value ?? []); else warns.push('Exams');
        if (forumR.status === 'fulfilled') { this.posts.set(forumR.value.content ?? []); this.postsTotal.set(forumR.value.totalElements ?? 0); } else warns.push('Forum');
        if (compR.status === 'fulfilled') this.complaints.set(compR.value ?? []); else warns.push('Support');
      } else if (role === 'TEACHER') {
        const [coursesR, classesR, examsR, forumR, compR] = await Promise.allSettled([
          firstValueFrom(this.courseApi.list({ page: 0, size: 8 })),
          firstValueFrom(this.classApi.list(userId ? { instructorId: userId } : undefined)),
          firstValueFrom(this.examApi.list()),
          firstValueFrom(this.forumApi.listPosts({ page: 0, size: 5 })),
          firstValueFrom(this.complaintApi.listMine())
        ]);
        if (coursesR.status === 'fulfilled') { this.courses.set(coursesR.value.content ?? []); this.coursesTotal.set(coursesR.value.totalElements ?? 0); } else warns.push('Courses');
        if (classesR.status === 'fulfilled') this.classes.set(classesR.value ?? []); else warns.push('Classes');
        if (examsR.status === 'fulfilled') this.exams.set(examsR.value ?? []); else warns.push('Exams');
        if (forumR.status === 'fulfilled') { this.posts.set(forumR.value.content ?? []); this.postsTotal.set(forumR.value.totalElements ?? 0); } else warns.push('Forum');
        if (compR.status === 'fulfilled') this.complaints.set(compR.value ?? []); else warns.push('Support');
      } else {
        const [usersR, payR, refundR, statsR, compR, coursesR, classesR, examsR, forumR] = await Promise.allSettled([
          firstValueFrom(this.userApi.listAdmin()),
          firstValueFrom(this.paymentApi.searchAdmin({ status: 'PENDING', page: 0, size: 6 })),
          firstValueFrom(this.paymentApi.listRefundRequests({ status: 'REQUESTED', page: 0, size: 6 })),
          firstValueFrom(this.complaintApi.getStats()),
          firstValueFrom(this.complaintApi.listAdmin({ status: 'OPEN' })),
          firstValueFrom(this.courseApi.list({ page: 0, size: 6 })),
          firstValueFrom(this.classApi.list()),
          firstValueFrom(this.examApi.list()),
          firstValueFrom(this.forumApi.listPosts({ page: 0, size: 5 }))
        ]);
        if (usersR.status === 'fulfilled') this.users.set(usersR.value ?? []); else warns.push('Users');
        if (payR.status === 'fulfilled') { this.payments.set(payR.value.content ?? []); this.adminPendingPaymentsTotal.set(payR.value.totalElements ?? 0); } else warns.push('Payments');
        if (refundR.status === 'fulfilled') { this.refunds.set(refundR.value.content ?? []); this.adminPendingRefundsTotal.set(refundR.value.totalElements ?? 0); } else warns.push('Refunds');
        if (statsR.status === 'fulfilled') this.complaintStats.set(statsR.value); else warns.push('Complaint Stats');
        if (compR.status === 'fulfilled') this.complaints.set(compR.value ?? []); else warns.push('Complaints');
        if (coursesR.status === 'fulfilled') { this.courses.set(coursesR.value.content ?? []); this.coursesTotal.set(coursesR.value.totalElements ?? 0); } else warns.push('Courses');
        if (classesR.status === 'fulfilled') this.classes.set(classesR.value ?? []); else warns.push('Classes');
        if (examsR.status === 'fulfilled') this.exams.set(examsR.value ?? []); else warns.push('Exams');
        if (forumR.status === 'fulfilled') { this.posts.set(forumR.value.content ?? []); this.postsTotal.set(forumR.value.totalElements ?? 0); } else warns.push('Forum');
      }
      this.warnings.set(warns);
    } finally {
      this.loading.set(false);
    }
  }
}
