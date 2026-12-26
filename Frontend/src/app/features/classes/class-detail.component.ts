import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { ClassService } from '../../core/services/class.service';
import { CourseService } from '../../core/services/course.service';
import { ToastService } from '../../core/services/toast.service';
import { Classroom, ClassSession, CourseDetail, Enrollment, SessionStatus } from '../../core/models/models';
import { extractErrorMessage, formatDate, formatMoney } from '../../core/utils/format';
import { StatusBadgeComponent } from '../../shared/components/status-badge.component';
import { LoadingStateComponent } from '../../shared/components/loading-state.component';
import { ConfirmModalComponent } from '../../shared/components/confirm-modal.component';

@Component({
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, StatusBadgeComponent, LoadingStateComponent, ConfirmModalComponent],
  template: `
    <a routerLink="/app/classes" class="back-link">← Back to classes</a>

    @if (loading()) {
      <app-loading-state label="Loading class details…" />
    } @else if (error()) {
      <div class="alert alert-error"><span>{{ error() }}</span><button type="button" (click)="load()">Retry</button></div>
    } @else {
      @if (classroom(); as cl) {
      <section class="page-heading">
        <div>
          <div class="flex-row">
            <span class="eyebrow">Class #{{ cl.id }}</span>
            <app-status-badge [status]="cl.status" />
          </div>
          <h1>{{ cl.name }}</h1>
          <p>{{ cl.description || 'Structured learning class.' }}</p>
        </div>
        <div class="heading-actions">
          @if (auth.role() === 'STUDENT') {
            @if (myEnrollment(); as enr) {
              <app-status-badge [status]="enr.status" />
              @if (enr.status === 'PENDING_PAYMENT') {
                <a [routerLink]="['/app/payments']" [queryParams]="{ enrollmentId: enr.id }" class="btn btn-primary">
                  Complete Payment →
                </a>
              }
            } @else {
              <button type="button" class="btn btn-primary" [disabled]="enrolling() || cl.status !== 'ACTIVE'" (click)="enroll()">
                {{ enrolling() ? 'Enrolling…' : 'Enroll in This Class' }}
              </button>
            }
          }
          @if (course()) {
            <a [routerLink]="['/app/courses', course()!.id]" class="btn btn-outline">View Course</a>
          }
        </div>
      </section>

      <div class="summary-box" style="grid-template-columns: repeat(4, minmax(0, 1fr));">
        <div class="summary-item"><small>Course</small><b>{{ course()?.title || ('Course #' + cl.courseId) }}</b></div>
        <div class="summary-item"><small>Course Price</small><b>{{ course() ? fmtMoney(course()!.price, course()!.currency || 'EUR') : '—' }}</b></div>
        <div class="summary-item"><small>Capacity</small><b>{{ cl.capacity }} seats</b></div>
        <div class="summary-item"><small>Sessions</small><b>{{ sessions().length }}</b></div>
      </div>

      <div class="detail-grid">
        <section class="panel">
          <div class="panel-head">
            <div><div class="eyebrow">Schedule</div><h3>Class Sessions</h3></div>
            @if (canManage()) {
              <button type="button" class="btn btn-soft btn-sm" (click)="showSessionForm.set(!showSessionForm())">
                {{ showSessionForm() ? 'Close' : '+ Add Session' }}
              </button>
            }
          </div>

          @if (showSessionForm() && canManage()) {
            <form class="form-panel" style="background: var(--surface-alt);" [formGroup]="sessionForm" (ngSubmit)="createSession()">
              <div class="form-grid">
                <div class="form-field full"><label>Title *</label><input type="text" formControlName="title" placeholder="Live Q&A — Module 1" /></div>
                <div class="form-field"><label>Start *</label><input type="datetime-local" formControlName="startDate" /></div>
                <div class="form-field"><label>End *</label><input type="datetime-local" formControlName="endDate" /></div>
                <div class="form-field full"><label>Meeting link</label><input type="url" formControlName="meetingLink" placeholder="https://meet.example.com/..." /></div>
              </div>
              <div class="form-actions">
                <button type="button" class="btn btn-quiet btn-sm" (click)="showSessionForm.set(false)">Cancel</button>
                <button type="submit" class="btn btn-primary btn-sm" [disabled]="saving() || sessionForm.invalid">Save session</button>
              </div>
            </form>
          }

          <div class="mini-list">
            @for (s of sessions(); track s.id) {
              <div class="mini-row" style="align-items: flex-start;">
                <div>
                  <b>{{ s.title }}</b>
                  <small>{{ fmtDate(s.startDate) }} → {{ fmtDate(s.endDate) }}</small>
                  @if (s.meetingLink) {
                    <a [href]="s.meetingLink" target="_blank" rel="noopener" class="text-link mt-1" style="font-size: 13.5px;">Join meeting ↗</a>
                  }
                </div>
                <div class="flex-row" style="flex-wrap: wrap; justify-content: flex-end;">
                  <app-status-badge [status]="s.status" />
                  @if (canManage()) {
                    <select [value]="s.status" (change)="changeSessionStatus(s, $any($event.target).value)" style="padding: 5px 8px; border-radius: 7px; border: 1px solid var(--line-strong); font-size: 13px;">
                      <option value="PLANNED">PLANNED</option>
                      <option value="COMPLETED">COMPLETED</option>
                      <option value="CANCELLED">CANCELLED</option>
                    </select>
                    <button type="button" class="action-link danger" (click)="pendingDeleteSession.set(s)">Delete</button>
                  }
                </div>
              </div>
            } @empty {
              <p class="muted" style="padding: 16px 0;">No sessions scheduled yet.</p>
            }
          </div>
        </section>

        @if (canManage()) {
          <section class="panel">
            <div class="panel-head">
              <div><div class="eyebrow">Roster</div><h3>Enrolled Students</h3></div>
              <span class="count-chip">{{ enrollments().length }}</span>
            </div>
            <div class="mini-list">
              @for (e of enrollments(); track e.id) {
                <div class="mini-row">
                  <div>
                    <b class="mono" style="font-size: 13px;">{{ e.studentId }}</b>
                    <small>Enrollment #{{ e.id }} · {{ fmtDate(e.enrolledAt, false) }}</small>
                  </div>
                  <app-status-badge [status]="e.status" />
                </div>
              } @empty {
                <p class="muted" style="padding: 12px 0;">No students enrolled in this class yet.</p>
              }
            </div>
          </section>
        } @else {
          <section class="panel">
            <div class="panel-head"><div><div class="eyebrow">Your Enrollment</div><h3>Access Status</h3></div></div>
            @if (myEnrollment(); as enr) {
              <div class="summary-box" style="grid-template-columns: 1fr;">
                <div class="summary-item"><small>Enrollment ID</small><b>#{{ enr.id }}</b></div>
                <div class="summary-item"><small>Status</small><app-status-badge [status]="enr.status" /></div>
                <div class="summary-item"><small>Enrolled At</small><b>{{ fmtDate(enr.enrolledAt) }}</b></div>
              </div>
              @if (enr.status === 'PENDING_PAYMENT') {
                <a [routerLink]="['/app/payments']" [queryParams]="{ enrollmentId: enr.id }" class="btn btn-primary" style="width: 100%;">
                  Proceed to Payment →
                </a>
              }
            } @else {
              <p class="muted mb-2">You are not yet enrolled in this class. Enroll now to reserve your seat and proceed to payment.</p>
              <button type="button" class="btn btn-primary" style="width: 100%;" [disabled]="enrolling() || cl.status !== 'ACTIVE'" (click)="enroll()">
                {{ enrolling() ? 'Enrolling…' : 'Enroll Now' }}
              </button>
            }
          </section>
        }
      </div>
    }
    }

    <app-confirm-modal
      [open]="!!pendingDeleteSession()"
      title="Delete session?"
      [message]="'Delete session &quot;' + (pendingDeleteSession()?.title || '') + '&quot;?'"
      confirmLabel="Delete"
      [danger]="true"
      (confirmed)="confirmDeleteSession()"
      (cancelled)="pendingDeleteSession.set(null)"
    />
  `
})
export class ClassDetailComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  auth = inject(AuthService);
  private classApi = inject(ClassService);
  private courseApi = inject(CourseService);
  private fb = inject(FormBuilder);
  private toast = inject(ToastService);

  loading = signal(true);
  saving = signal(false);
  enrolling = signal(false);
  error = signal('');
  classroom = signal<Classroom | null>(null);
  course = signal<CourseDetail | null>(null);
  sessions = signal<ClassSession[]>([]);
  enrollments = signal<Enrollment[]>([]);
  showSessionForm = signal(false);
  pendingDeleteSession = signal<ClassSession | null>(null);

  readonly fmtDate = formatDate;
  readonly fmtMoney = formatMoney;
  canManage = computed(() => this.auth.hasRole('TEACHER', 'ADMIN'));

  myEnrollment = computed(() => {
    const cl = this.classroom();
    if (!cl) return undefined;
    return this.enrollments().find(e => e.classroomId === cl.id && e.status !== 'CANCELLED');
  });

  sessionForm = this.fb.nonNullable.group({
    title: ['', Validators.required],
    startDate: ['', Validators.required],
    endDate: ['', Validators.required],
    meetingLink: ['']
  });

  private classId = 0;

  ngOnInit(): void {
    this.route.paramMap.subscribe(params => {
      this.classId = Number(params.get('id'));
      void this.load();
    });
  }

  async load(): Promise<void> {
    this.loading.set(true);
    this.error.set('');
    try {
      const cl = await firstValueFrom(this.classApi.getById(this.classId));
      this.classroom.set(cl);

      const [courseR, sessionsR] = await Promise.allSettled([
        firstValueFrom(this.courseApi.getById(cl.courseId)),
        firstValueFrom(this.classApi.listSessions(cl.id))
      ]);
      if (courseR.status === 'fulfilled') this.course.set(courseR.value);
      if (sessionsR.status === 'fulfilled') this.sessions.set(sessionsR.value ?? []);

      if (this.canManage()) {
        const roster = await firstValueFrom(this.classApi.getClassEnrollments(cl.id)).catch(() => [] as Enrollment[]);
        this.enrollments.set(roster ?? []);
      } else if (this.auth.user()?.id) {
        const mine = await firstValueFrom(this.classApi.getStudentEnrollments(this.auth.user()!.id)).catch(() => [] as Enrollment[]);
        this.enrollments.set(mine ?? []);
      }
    } catch (err) {
      this.error.set(extractErrorMessage(err, 'Could not load class details.'));
    } finally {
      this.loading.set(false);
    }
  }

  async enroll(): Promise<void> {
    this.enrolling.set(true);
    try {
      const enrollment = await firstValueFrom(this.classApi.enroll(this.classId));
      this.toast.success(`Enrolled! Status: ${enrollment.status}. Continuing to payment…`);
      await this.router.navigate(['/app/payments'], { queryParams: { enrollmentId: enrollment.id } });
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not enroll in this class.'));
    } finally {
      this.enrolling.set(false);
    }
  }

  async createSession(): Promise<void> {
    if (this.sessionForm.invalid) return;
    this.saving.set(true);
    try {
      const raw = this.sessionForm.getRawValue();
      await firstValueFrom(this.classApi.createSession(this.classId, raw));
      this.showSessionForm.set(false);
      this.sessionForm.reset();
      this.toast.success('Session added.');
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not create session.'));
    } finally {
      this.saving.set(false);
    }
  }

  async changeSessionStatus(s: ClassSession, status: SessionStatus): Promise<void> {
    try {
      await firstValueFrom(this.classApi.updateSessionStatus(s.id, status));
      this.toast.success(`Session status updated to ${status}.`);
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not update session status.'));
    }
  }

  async confirmDeleteSession(): Promise<void> {
    const s = this.pendingDeleteSession();
    if (!s) return;
    try {
      await firstValueFrom(this.classApi.deleteSession(s.id));
      this.pendingDeleteSession.set(null);
      this.toast.success('Session deleted.');
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not delete session.'));
    }
  }
}
