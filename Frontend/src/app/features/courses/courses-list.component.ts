import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { CourseService } from '../../core/services/course.service';
import { ToastService } from '../../core/services/toast.service';
import { CourseStatus, CourseSummary } from '../../core/models/models';
import { extractErrorMessage } from '../../core/utils/format';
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
        <div class="eyebrow">Course Catalog</div>
        <h1>{{ canManage() ? 'Manage Courses' : 'Explore Courses' }}</h1>
        <p>{{ canManage() ? 'Create, edit, publish, and organize course content.' : 'Browse published courses and discover classes you can join.' }}</p>
      </div>
      <div class="heading-actions">
        @if (canManage()) {
          <button type="button" class="btn btn-primary" (click)="toggleCreate()">
            {{ showForm() ? 'Close Form' : '+ Create Course' }}
          </button>
        }
      </div>
    </section>

    @if (showForm() && canManage()) {
      <form class="form-panel" [formGroup]="form" (ngSubmit)="createCourse()">
        <h3>Create a new course</h3>
        <div class="form-grid">
          <div class="form-field">
            <label for="title">Course title *</label>
            <input id="title" type="text" formControlName="title" placeholder="e.g. Modern Spring Boot Microservices" />
            @if (form.controls.title.touched && form.controls.title.invalid) {
              <span class="field-error">Title is required (max 150 characters).</span>
            }
          </div>
          <div class="form-field">
            <label for="category">Category</label>
            <input id="category" type="text" formControlName="category" placeholder="e.g. Backend, Design, AI" />
          </div>
          <div class="form-field">
            <label for="level">Level</label>
            <select id="level" formControlName="level">
              <option value="BEGINNER">Beginner</option>
              <option value="INTERMEDIATE">Intermediate</option>
              <option value="ADVANCED">Advanced</option>
            </select>
          </div>
          <div class="form-field">
            <label for="price">Price</label>
            <input id="price" type="number" min="0" step="0.01" formControlName="price" />
          </div>
          <div class="form-field">
            <label for="currency">Currency (ISO 3-letter)</label>
            <select id="currency" formControlName="currency">
              <option value="EUR">EUR</option>
              <option value="USD">USD</option>
              <option value="TND">TND</option>
            </select>
          </div>
          <div class="form-field full">
            <label for="description">Description</label>
            <textarea id="description" rows="3" formControlName="description" placeholder="What will students learn in this course?"></textarea>
          </div>
        </div>
        <p class="field-hint mt-1">New courses are saved as drafts. You can add lessons and publish them from the course details page.</p>
        <div class="form-actions">
          <button type="button" class="btn btn-quiet" (click)="showForm.set(false)">Cancel</button>
          <button type="submit" class="btn btn-primary" [disabled]="saving() || form.invalid">
            {{ saving() ? 'Saving…' : 'Save draft course' }}
          </button>
        </div>
      </form>
    }

    <div class="toolbar">
      <div class="search-box">
        <span>⌕</span>
        <input
          type="text"
          [value]="search()"
          (input)="search.set($any($event.target).value)"
          (keyup.enter)="load(0)"
          placeholder="Search courses by title or keyword…"
        />
      </div>
      @if (canManage()) {
        <select [value]="statusFilter()" (change)="statusFilter.set($any($event.target).value); load(0)">
          <option value="">All statuses</option>
          <option value="PUBLISHED">Published</option>
          <option value="DRAFT">Draft</option>
          <option value="ARCHIVED">Archived</option>
        </select>
      }
      <button type="button" class="btn btn-outline" (click)="load(0)">Search</button>
    </div>

    @if (error()) {
      <div class="alert alert-error">
        <span>{{ error() }}</span>
        <button type="button" (click)="load(page())">Retry</button>
      </div>
    }

    @if (loading()) {
      <app-loading-state label="Loading courses…" />
    } @else {
      <div class="content-grid">
        @for (course of courses(); track course.id; let i = $index) {
          <article class="course-card">
            <div class="course-art" [class]="'course-art tone-' + (i % 4)">
              <span class="course-art-icon">{{ glyph(i) }}</span>
              <small>{{ course.category || 'Skillora Course' }}</small>
            </div>
            <div class="course-body">
              <div class="card-meta">
                <app-status-badge [status]="course.status" />
                <span>{{ course.level || 'All levels' }}</span>
              </div>
              <h3>{{ course.title }}</h3>
              <p>Course #{{ course.id }} · Open details to view the full syllabus, lessons, resources, and available classes.</p>
              <div class="course-footer">
                <span class="price-tag">{{ course.price != null ? course.price.toFixed(2) : '0.00' }}</span>
                <div class="flex-row" style="gap: 4px;">
                  @if (canManage()) {
                    <button type="button" class="action-link" (click)="togglePublish(course)">
                      {{ course.status === 'PUBLISHED' ? 'Unpublish' : 'Publish' }}
                    </button>
                    <button type="button" class="action-link danger" (click)="pendingDelete.set(course)">Delete</button>
                  }
                  <a [routerLink]="['/app/courses', course.id]" class="btn btn-soft btn-sm">Details →</a>
                </div>
              </div>
            </div>
          </article>
        } @empty {
          <app-empty-state
            icon="📚"
            title="No courses found"
            [message]="canManage() ? 'Try changing your filters or create your first course.' : 'No published courses match your search right now.'"
          />
        }
      </div>

      @if (totalPages() > 1) {
        <div class="pagination">
          <span>Showing page {{ page() + 1 }} of {{ totalPages() }} ({{ totalElements() }} courses)</span>
          <div class="pagination-controls">
            <button type="button" class="btn btn-outline btn-sm" [disabled]="page() === 0" (click)="load(page() - 1)">Previous</button>
            <button type="button" class="btn btn-outline btn-sm" [disabled]="page() + 1 >= totalPages()" (click)="load(page() + 1)">Next</button>
          </div>
        </div>
      }
    }

    <app-confirm-modal
      [open]="!!pendingDelete()"
      title="Delete course?"
      [message]="'Are you sure you want to delete &quot;' + (pendingDelete()?.title || '') + '&quot;? This action cannot be undone.'"
      confirmLabel="Delete course"
      [danger]="true"
      [busy]="deleting()"
      (confirmed)="confirmDelete()"
      (cancelled)="pendingDelete.set(null)"
    />
  `
})
export class CoursesListComponent implements OnInit {
  auth = inject(AuthService);
  private courseApi = inject(CourseService);
  private fb = inject(FormBuilder);
  private toast = inject(ToastService);

  loading = signal(true);
  saving = signal(false);
  deleting = signal(false);
  error = signal('');
  courses = signal<CourseSummary[]>([]);
  page = signal(0);
  totalPages = signal(0);
  totalElements = signal(0);
  search = signal('');
  statusFilter = signal<CourseStatus | ''>('');
  showForm = signal(false);
  pendingDelete = signal<CourseSummary | null>(null);

  canManage = computed(() => this.auth.hasRole('TEACHER', 'ADMIN'));

  form = this.fb.nonNullable.group({
    title: ['', [Validators.required, Validators.maxLength(150)]],
    category: [''],
    level: ['BEGINNER'],
    price: [0, [Validators.min(0)]],
    currency: ['EUR'],
    description: ['']
  });

  ngOnInit(): void {
    void this.load(0);
  }

  glyph(index: number): string {
    return ['✳', '◈', '⌘', '✦'][index % 4];
  }

  toggleCreate(): void {
    this.showForm.update(v => !v);
  }

  async load(pageIndex: number): Promise<void> {
    this.loading.set(true);
    this.error.set('');
    try {
      const res = await firstValueFrom(
        this.courseApi.list({
          search: this.search(),
          status: this.canManage() ? this.statusFilter() : 'PUBLISHED',
          page: pageIndex,
          size: 12
        })
      );
      this.courses.set(res.content ?? []);
      this.page.set(res.page ?? pageIndex);
      this.totalPages.set(res.totalPages ?? 0);
      this.totalElements.set(res.totalElements ?? 0);
    } catch (err) {
      this.error.set(extractErrorMessage(err, 'Could not load courses.'));
    } finally {
      this.loading.set(false);
    }
  }

  async createCourse(): Promise<void> {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    try {
      const raw = this.form.getRawValue();
      await firstValueFrom(this.courseApi.create({ ...raw, status: 'DRAFT' }));
      this.toast.success('Course created as a draft.');
      this.form.reset({ title: '', category: '', level: 'BEGINNER', price: 0, currency: 'EUR', description: '' });
      this.showForm.set(false);
      await this.load(0);
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not create course.'));
    } finally {
      this.saving.set(false);
    }
  }

  async togglePublish(course: CourseSummary): Promise<void> {
    try {
      if (course.status === 'PUBLISHED') {
        await firstValueFrom(this.courseApi.unpublish(course.id));
        this.toast.success(`"${course.title}" moved back to draft.`);
      } else {
        await firstValueFrom(this.courseApi.publish(course.id));
        this.toast.success(`"${course.title}" is now published.`);
      }
      await this.load(this.page());
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not update course status.'));
    }
  }

  async confirmDelete(): Promise<void> {
    const target = this.pendingDelete();
    if (!target) return;
    this.deleting.set(true);
    try {
      await firstValueFrom(this.courseApi.delete(target.id));
      this.pendingDelete.set(null);
      this.toast.success('Course deleted.');
      await this.load(this.page());
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not delete course.'));
    } finally {
      this.deleting.set(false);
    }
  }
}
