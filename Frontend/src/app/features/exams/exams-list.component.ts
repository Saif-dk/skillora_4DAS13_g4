import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { ExamService } from '../../core/services/exam.service';
import { CourseService } from '../../core/services/course.service';
import { ToastService } from '../../core/services/toast.service';
import { CourseSummary, Exam } from '../../core/models/models';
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
        <div class="eyebrow">Assessments</div>
        <h1>Exams</h1>
        <p>{{ canManage() ? 'Create, schedule, publish, and manage exam questions.' : 'View scheduled exams and instructions for your courses.' }}</p>
      </div>
      <div class="heading-actions">
        @if (canManage()) {
          <button type="button" class="btn btn-primary" (click)="showForm.set(!showForm())">
            {{ showForm() ? 'Close Form' : '+ Create Exam' }}
          </button>
        }
      </div>
    </section>

    @if (showForm() && canManage()) {
      <form class="form-panel" [formGroup]="form" (ngSubmit)="createExam()">
        <h3>Schedule a new exam</h3>
        <div class="form-grid">
          <div class="form-field">
            <label for="titre">Title *</label>
            <input id="titre" type="text" formControlName="titre" placeholder="e.g. Midterm Assessment" />
          </div>
          <div class="form-field">
            <label for="courseId">Course *</label>
            <select id="courseId" formControlName="courseId">
              <option value="">Select course…</option>
              @for (c of courses(); track c.id) {
                <option [value]="c.id">{{ c.title }} (#{{ c.id }})</option>
              }
            </select>
          </div>
          <div class="form-field">
            <label for="dateExamen">Exam date & time (must be future) *</label>
            <input id="dateExamen" type="datetime-local" formControlName="dateExamen" />
          </div>
          <div class="form-field">
            <label for="duree">Duration (minutes) *</label>
            <input id="duree" type="number" min="5" formControlName="duree" />
          </div>
          <div class="form-field full">
            <label for="description">Description / instructions</label>
            <textarea id="description" rows="3" formControlName="description"></textarea>
          </div>
        </div>
        <div class="form-actions">
          <button type="button" class="btn btn-quiet" (click)="showForm.set(false)">Cancel</button>
          <button type="submit" class="btn btn-primary" [disabled]="saving() || form.invalid">
            {{ saving() ? 'Creating…' : 'Create Draft Exam' }}
          </button>
        </div>
      </form>
    }

    <div class="toolbar">
      <select [value]="courseFilter()" (change)="courseFilter.set($any($event.target).value); load()">
        <option value="">All courses</option>
        @for (c of courses(); track c.id) {
          <option [value]="c.id">{{ c.title }}</option>
        }
      </select>
    </div>

    @if (error()) {
      <div class="alert alert-error"><span>{{ error() }}</span><button type="button" (click)="load()">Retry</button></div>
    }

    @if (loading()) {
      <app-loading-state label="Loading exams…" />
    } @else {
      <div class="panel">
        <div class="panel-head">
          <div><div class="eyebrow">Schedule</div><h3>Available Exams</h3></div>
          <span class="count-chip">{{ displayedExams().length }} exam(s)</span>
        </div>

        @if (displayedExams().length) {
          <div class="table-wrap">
            <table class="clean-table">
              <thead>
                <tr>
                  <th>Exam</th>
                  <th>Course</th>
                  <th>Date</th>
                  <th>Duration</th>
                  <th>Total Points</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                @for (ex of displayedExams(); track ex.id) {
                  <tr>
                    <td>
                      <span class="cell-primary">{{ ex.titre }}</span>
                      <span class="cell-sub">{{ ex.description || 'Course assessment' }}</span>
                    </td>
                    <td>{{ courseTitle(ex.courseId) }}</td>
                    <td>{{ fmtDate(ex.dateExamen) }}</td>
                    <td>{{ ex.duree }} min</td>
                    <td><b>{{ ex.noteTotale }} pts</b></td>
                    <td><app-status-badge [status]="ex.statut" /></td>
                    <td>
                      <div class="table-actions">
                        <a [routerLink]="['/app/exams', ex.id]" class="action-link">{{ canManage() ? 'Manage →' : 'Details →' }}</a>
                        @if (canManage() && ex.statut === 'BROUILLON') {
                          <button type="button" class="action-link success" (click)="publishExam(ex)">Publish</button>
                        }
                        @if (canManage()) {
                          <button type="button" class="action-link danger" (click)="pendingDelete.set(ex)">Delete</button>
                        }
                      </div>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        } @else {
          <app-empty-state icon="📝" title="No exams found" message="Published exams will appear here once scheduled." />
        }
      </div>
    }

    <app-confirm-modal
      [open]="!!pendingDelete()"
      title="Delete exam?"
      [message]="'Delete exam &quot;' + (pendingDelete()?.titre || '') + '&quot;?'"
      confirmLabel="Delete"
      [danger]="true"
      (confirmed)="confirmDelete()"
      (cancelled)="pendingDelete.set(null)"
    />
  `
})
export class ExamsListComponent implements OnInit {
  auth = inject(AuthService);
  private examApi = inject(ExamService);
  private courseApi = inject(CourseService);
  private fb = inject(FormBuilder);
  private toast = inject(ToastService);

  loading = signal(true);
  saving = signal(false);
  error = signal('');
  exams = signal<Exam[]>([]);
  courses = signal<CourseSummary[]>([]);
  courseFilter = signal('');
  showForm = signal(false);
  pendingDelete = signal<Exam | null>(null);

  readonly fmtDate = formatDate;
  canManage = computed(() => this.auth.hasRole('TEACHER', 'ADMIN'));

  displayedExams = computed(() => {
    const list = this.exams();
    return this.canManage() ? list : list.filter(e => e.statut === 'PUBLIE');
  });

  form = this.fb.nonNullable.group({
    titre: ['', Validators.required],
    courseId: ['', Validators.required],
    dateExamen: ['', Validators.required],
    duree: [60, [Validators.required, Validators.min(5)]],
    description: ['']
  });

  ngOnInit(): void {
    void this.load();
  }

  async load(): Promise<void> {
    this.loading.set(true);
    this.error.set('');
    try {
      const [exams, coursesRes] = await Promise.all([
        firstValueFrom(this.examApi.list(this.courseFilter() || undefined)),
        firstValueFrom(this.courseApi.list({ page: 0, size: 100 })).catch(() => ({ content: [] as CourseSummary[] }))
      ]);
      this.exams.set(exams ?? []);
      this.courses.set(coursesRes.content ?? []);
    } catch (err) {
      this.error.set(extractErrorMessage(err, 'Could not load exams.'));
    } finally {
      this.loading.set(false);
    }
  }

  courseTitle(courseId: string): string {
    return this.courses().find(c => String(c.id) === String(courseId))?.title || `Course #${courseId}`;
  }

  async createExam(): Promise<void> {
    if (this.form.invalid) return;
    this.saving.set(true);
    try {
      const raw = this.form.getRawValue();
      await firstValueFrom(
        this.examApi.create({
          titre: raw.titre,
          description: raw.description,
          dateExamen: raw.dateExamen,
          duree: Number(raw.duree),
          courseId: raw.courseId,
          teacherId: this.auth.user()?.id || ''
        })
      );
      this.form.reset({ titre: '', courseId: '', dateExamen: '', duree: 60, description: '' });
      this.showForm.set(false);
      this.toast.success('Exam created as draft.');
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not create exam.'));
    } finally {
      this.saving.set(false);
    }
  }

  async publishExam(ex: Exam): Promise<void> {
    try {
      await firstValueFrom(this.examApi.publish(ex.id));
      this.toast.success(`"${ex.titre}" is now published.`);
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not publish exam.'));
    }
  }

  async confirmDelete(): Promise<void> {
    const ex = this.pendingDelete();
    if (!ex) return;
    try {
      await firstValueFrom(this.examApi.delete(ex.id));
      this.pendingDelete.set(null);
      this.toast.success('Exam deleted.');
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not delete exam.'));
    }
  }
}
