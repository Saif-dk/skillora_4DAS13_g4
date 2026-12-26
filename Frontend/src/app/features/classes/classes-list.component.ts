import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { ClassService } from '../../core/services/class.service';
import { CourseService } from '../../core/services/course.service';
import { UserService } from '../../core/services/user.service';
import { ToastService } from '../../core/services/toast.service';
import { Classroom, CourseSummary, Enrollment, UserProfile } from '../../core/models/models';
import { extractErrorMessage, formatDate } from '../../core/utils/format';
import { StatusBadgeComponent } from '../../shared/components/status-badge.component';
import { LoadingStateComponent } from '../../shared/components/loading-state.component';
import { EmptyStateComponent } from '../../shared/components/empty-state.component';
import { ConfirmModalComponent } from '../../shared/components/confirm-modal.component';

@Component({
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, StatusBadgeComponent, LoadingStateComponent, EmptyStateComponent, ConfirmModalComponent],
  template: `
    <section class="page-heading">
      <div>
        <div class="eyebrow">{{ mode() === 'learning' ? 'My Learning' : 'Classrooms' }}</div>
        <h1>{{ mode() === 'learning' ? 'My Enrolled Classes' : 'Classes' }}</h1>
        <p>
          {{
            mode() === 'learning'
              ? 'Track your enrollment statuses and complete any pending payments.'
              : auth.role() === 'STUDENT'
                ? 'Browse available classes and enroll using your authenticated account.'
                : 'Create and manage classes, sessions, and enrolled students.'
          }}
        </p>
      </div>
      <div class="heading-actions">
        @if (canManage() && mode() !== 'learning') {
          <button type="button" class="btn btn-primary" (click)="showForm.set(!showForm())">
            {{ showForm() ? 'Close Form' : '+ Create Class' }}
          </button>
        }
        @if (auth.role() === 'STUDENT') {
          <a [routerLink]="mode() === 'learning' ? '/app/classes' : '/app/learning'" class="btn btn-outline">
            {{ mode() === 'learning' ? 'Browse All Classes' : 'My Learning' }}
          </a>
        }
      </div>
    </section>

    @if (showForm() && canManage()) {
      <form class="form-panel" [formGroup]="form" (ngSubmit)="createClass()">
        <h3>Create a new class</h3>
        <div class="form-grid">
          <div class="form-field">
            <label for="name">Class name *</label>
            <input id="name" type="text" formControlName="name" placeholder="e.g. Cohort A — Spring 2026" />
          </div>
          <div class="form-field">
            <label for="courseId">Course *</label>
            <select id="courseId" formControlName="courseId">
              <option value="">Select a course…</option>
              @for (c of courses(); track c.id) {
                <option [value]="c.id">{{ c.title }} (#{{ c.id }} · {{ c.status }})</option>
              }
            </select>
          </div>
          <div class="form-field">
            <label for="capacity">Capacity *</label>
            <input id="capacity" type="number" min="1" formControlName="capacity" />
          </div>
          <div class="form-field">
            <label for="instructorId">Instructor *</label>
            @if (auth.role() === 'ADMIN' && teachers().length) {
              <select id="instructorId" formControlName="instructorId">
                <option value="">Select instructor…</option>
                @for (t of teachers(); track t.id) {
                  <option [value]="t.id">{{ t.firstName }} {{ t.lastName }} ({{ t.email }})</option>
                }
              </select>
            } @else {
              <input id="instructorId" type="text" formControlName="instructorId" />
            }
          </div>
          <div class="form-field full">
            <label for="description">Description</label>
            <textarea id="description" rows="3" formControlName="description" placeholder="Schedule notes or class overview…"></textarea>
          </div>
        </div>
        <div class="form-actions">
          <button type="button" class="btn btn-quiet" (click)="showForm.set(false)">Cancel</button>
          <button type="submit" class="btn btn-primary" [disabled]="saving() || form.invalid">
            {{ saving() ? 'Creating…' : 'Create Class' }}
          </button>
        </div>
      </form>
    }

    @if (error()) {
      <div class="alert alert-error">
        <span>{{ error() }}</span>
        <button type="button" (click)="load()">Retry</button>
      </div>
    }

    @if (loading()) {
      <app-loading-state label="Loading classes…" />
    } @else if (mode() === 'learning') {
      <div class="panel">
        <div class="panel-head">
          <div>
            <div class="eyebrow">Enrollments</div>
            <h3>Your Class Enrollments</h3>
          </div>
          <span class="count-chip">{{ enrollments().length }} enrollment(s)</span>
        </div>

        @if (enrollments().length) {
          <div class="table-wrap">
            <table class="clean-table">
              <thead>
                <tr>
                  <th>Class</th>
                  <th>Course</th>
                  <th>Enrolled On</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                @for (enr of enrollments(); track enr.id) {
                  <tr>
                    <td>
                      <span class="cell-primary">{{ classTitle(enr.classroomId) }}</span>
                      <span class="cell-sub">Enrollment #{{ enr.id }}</span>
                    </td>
                    <td>{{ courseTitleForClass(enr.classroomId) }}</td>
                    <td>{{ fmtDate(enr.enrolledAt) }}</td>
                    <td><app-status-badge [status]="enr.status" /></td>
                    <td>
                      <div class="table-actions">
                        @if (enr.status === 'PENDING_PAYMENT') {
                          <a [routerLink]="['/app/payments']" [queryParams]="{ enrollmentId: enr.id }" class="btn btn-primary btn-sm">
                            Pay Now →
                          </a>
                        }
                        <a [routerLink]="['/app/classes', enr.classroomId]" class="action-link">Details</a>
                        @if (enr.status !== 'CANCELLED') {
                          <button type="button" class="action-link danger" (click)="pendingCancel.set(enr)">Cancel</button>
                        }
                      </div>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        } @else {
          <app-empty-state
            icon="🎓"
            title="No enrollments yet"
            message="Explore available classes and enroll to begin learning."
          >
            <a routerLink="/app/classes" class="btn btn-primary">Browse Classes</a>
          </app-empty-state>
        }
      </div>
    } @else {
      <div class="panel">
        <div class="panel-head">
          <div>
            <div class="eyebrow">Directory</div>
            <h3>Available Classes</h3>
          </div>
          <span class="count-chip">{{ classes().length }} class(es)</span>
        </div>

        @if (classes().length) {
          <div class="table-wrap">
            <table class="clean-table">
              <thead>
                <tr>
                  <th>Class</th>
                  <th>Course</th>
                  <th>Capacity</th>
                  <th>Sessions</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                @for (cl of classes(); track cl.id) {
                  <tr>
                    <td>
                      <span class="cell-primary">{{ cl.name }}</span>
                      <span class="cell-sub">{{ cl.description || 'Structured learning cohort' }}</span>
                    </td>
                    <td>{{ courseName(cl.courseId) }}</td>
                    <td>{{ cl.capacity }} seats</td>
                    <td>{{ cl.sessions?.length ?? 0 }}</td>
                    <td><app-status-badge [status]="cl.status" /></td>
                    <td>
                      <div class="table-actions">
                        @if (auth.role() === 'STUDENT') {
                          @if (myEnrollmentFor(cl.id); as enr) {
                            <app-status-badge [status]="enr.status" />
                            @if (enr.status === 'PENDING_PAYMENT') {
                              <a [routerLink]="['/app/payments']" [queryParams]="{ enrollmentId: enr.id }" class="btn btn-primary btn-sm">Pay</a>
                            }
                          } @else {
                            <button
                              type="button"
                              class="btn btn-primary btn-sm"
                              [disabled]="enrollingId() === cl.id || cl.status !== 'ACTIVE'"
                              (click)="enroll(cl)"
                            >
                              {{ enrollingId() === cl.id ? 'Enrolling…' : 'Enroll' }}
                            </button>
                          }
                        }
                        <a [routerLink]="['/app/classes', cl.id]" class="action-link">Details →</a>
                        @if (canManage()) {
                          <button type="button" class="action-link danger" (click)="pendingDeleteClass.set(cl)">Delete</button>
                        }
                      </div>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        } @else {
          <app-empty-state icon="👥" title="No classes available" message="Classes will appear here once created by an instructor." />
        }
      </div>
    }

    <!-- Post-enrollment confirmation modal leading directly to My Payments -->
    @if (enrolledResult(); as res) {
      <div class="modal-backdrop" (click)="enrolledResult.set(null)">
        <div class="modal-card" (click)="$event.stopPropagation()">
          <div class="modal-header">
            <div>
              <span class="eyebrow">Enrollment confirmed</span>
              <h2 style="margin-top: 6px;">You're registered in {{ res.classroom.name }}</h2>
            </div>
            <button type="button" class="modal-close" (click)="enrolledResult.set(null)">&times;</button>
          </div>
          <div class="summary-box">
            <div class="summary-item"><small>Enrollment ID</small><b>#{{ res.enrollment.id }}</b></div>
            <div class="summary-item"><small>Status</small><app-status-badge [status]="res.enrollment.status" /></div>
            <div class="summary-item"><small>Course</small><b>{{ courseName(res.classroom.courseId) }}</b></div>
            <div class="summary-item"><small>Enrolled At</small><b>{{ fmtDate(res.enrollment.enrolledAt) }}</b></div>
          </div>
          <div class="info-banner">
            <div>
              <b>Next step: Submit your payment request</b>
              <p>Your enrollment status is currently <strong>PENDING PAYMENT</strong>. Submit a payment request in My Payments so an administrator can approve it and activate your access.</p>
            </div>
          </div>
          <div class="form-actions">
            <button type="button" class="btn btn-outline" (click)="enrolledResult.set(null)">Stay here</button>
            <button type="button" class="btn btn-primary" (click)="goToPayment(res.enrollment.id)">
              Proceed to Payment →
            </button>
          </div>
        </div>
      </div>
    }

    <app-confirm-modal
      [open]="!!pendingDeleteClass()"
      title="Delete class?"
      [message]="'Delete &quot;' + (pendingDeleteClass()?.name || '') + '&quot;?'"
      confirmLabel="Delete"
      [danger]="true"
      (confirmed)="confirmDeleteClass()"
      (cancelled)="pendingDeleteClass.set(null)"
    />

    <app-confirm-modal
      [open]="!!pendingCancel()"
      title="Cancel enrollment?"
      [message]="'Cancel your enrollment #' + (pendingCancel()?.id || '') + '?'"
      confirmLabel="Cancel enrollment"
      [danger]="true"
      (confirmed)="confirmCancelEnrollment()"
      (cancelled)="pendingCancel.set(null)"
    />
  `
})
export class ClassesListComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  auth = inject(AuthService);
  private classApi = inject(ClassService);
  private courseApi = inject(CourseService);
  private userApi = inject(UserService);
  private fb = inject(FormBuilder);
  private toast = inject(ToastService);

  mode = signal<'classes' | 'learning'>('classes');
  loading = signal(true);
  saving = signal(false);
  enrollingId = signal<number | null>(null);
  error = signal('');
  classes = signal<Classroom[]>([]);
  courses = signal<CourseSummary[]>([]);
  teachers = signal<UserProfile[]>([]);
  enrollments = signal<Enrollment[]>([]);
  showForm = signal(false);
  enrolledResult = signal<{ enrollment: Enrollment; classroom: Classroom } | null>(null);
  pendingDeleteClass = signal<Classroom | null>(null);
  pendingCancel = signal<Enrollment | null>(null);

  readonly fmtDate = formatDate;
  canManage = computed(() => this.auth.hasRole('TEACHER', 'ADMIN'));

  form = this.fb.nonNullable.group({
    name: ['', Validators.required],
    courseId: ['', Validators.required],
    instructorId: ['', Validators.required],
    capacity: [20, [Validators.required, Validators.min(1)]],
    description: ['']
  });

  ngOnInit(): void {
    this.mode.set(this.route.snapshot.data['mode'] === 'learning' ? 'learning' : 'classes');
    this.form.patchValue({ instructorId: this.auth.user()?.id ?? '' });
    void this.load();
  }

  async load(): Promise<void> {
    this.loading.set(true);
    this.error.set('');
    try {
      const [classesRes, coursesRes] = await Promise.all([
        firstValueFrom(this.classApi.list()),
        firstValueFrom(this.courseApi.list({ page: 0, size: 100 })).catch(() => ({ content: [] as CourseSummary[] }))
      ]);
      this.classes.set(classesRes ?? []);
      this.courses.set(coursesRes.content ?? []);

      if (this.auth.role() === 'STUDENT' && this.auth.user()?.id) {
        const enr = await firstValueFrom(this.classApi.getStudentEnrollments(this.auth.user()!.id));
        this.enrollments.set(enr ?? []);
      }

      if (this.auth.role() === 'ADMIN') {
        const users = await firstValueFrom(this.userApi.listAdmin({ role: 'TEACHER' })).catch(() => [] as UserProfile[]);
        this.teachers.set(users ?? []);
      }
    } catch (err) {
      this.error.set(extractErrorMessage(err, 'Could not load classes.'));
    } finally {
      this.loading.set(false);
    }
  }

  courseName(courseId: string): string {
    return this.courses().find(c => String(c.id) === String(courseId))?.title || `Course #${courseId}`;
  }

  classTitle(classId: number): string {
    return this.classes().find(c => c.id === classId)?.name || `Class #${classId}`;
  }

  courseTitleForClass(classId: number): string {
    const cl = this.classes().find(c => c.id === classId);
    return cl ? this.courseName(cl.courseId) : '—';
  }

  myEnrollmentFor(classId: number): Enrollment | undefined {
    return this.enrollments().find(e => e.classroomId === classId && e.status !== 'CANCELLED');
  }

  async createClass(): Promise<void> {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    try {
      await firstValueFrom(this.classApi.create(this.form.getRawValue()));
      this.toast.success('Class created.');
      this.form.reset({ name: '', courseId: '', instructorId: this.auth.user()?.id ?? '', capacity: 20, description: '' });
      this.showForm.set(false);
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not create class.'));
    } finally {
      this.saving.set(false);
    }
  }

  async enroll(cl: Classroom): Promise<void> {
    this.enrollingId.set(cl.id);
    try {
      const enrollment = await firstValueFrom(this.classApi.enroll(cl.id));
      this.enrollments.update(list => [...list, enrollment]);
      this.enrolledResult.set({ enrollment, classroom: cl });
      this.toast.success(`Enrollment #${enrollment.id} created with status ${enrollment.status}.`);
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not enroll in this class.'));
    } finally {
      this.enrollingId.set(null);
    }
  }

  goToPayment(enrollmentId: number): void {
    this.enrolledResult.set(null);
    void this.router.navigate(['/app/payments'], { queryParams: { enrollmentId } });
  }

  async confirmDeleteClass(): Promise<void> {
    const cl = this.pendingDeleteClass();
    if (!cl) return;
    try {
      await firstValueFrom(this.classApi.delete(cl.id));
      this.pendingDeleteClass.set(null);
      this.toast.success('Class deleted.');
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not delete class.'));
    }
  }

  async confirmCancelEnrollment(): Promise<void> {
    const enr = this.pendingCancel();
    if (!enr) return;
    try {
      await firstValueFrom(this.classApi.cancelEnrollment(enr.id));
      this.pendingCancel.set(null);
      this.toast.success('Enrollment cancelled.');
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not cancel enrollment.'));
    }
  }
}
