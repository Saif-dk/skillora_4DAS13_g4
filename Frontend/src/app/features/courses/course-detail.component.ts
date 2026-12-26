import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { CourseService } from '../../core/services/course.service';
import { ClassService } from '../../core/services/class.service';
import { ToastService } from '../../core/services/toast.service';
import { Classroom, CourseDetail, Enrollment, LessonItem, ResourceType } from '../../core/models/models';
import { extractErrorMessage, formatDate, formatMoney } from '../../core/utils/format';
import { StatusBadgeComponent } from '../../shared/components/status-badge.component';
import { LoadingStateComponent } from '../../shared/components/loading-state.component';
import { ConfirmModalComponent } from '../../shared/components/confirm-modal.component';

@Component({
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, StatusBadgeComponent, LoadingStateComponent, ConfirmModalComponent],
  template: `
    <a routerLink="/app/courses" class="back-link">← Back to courses</a>

    @if (loading()) {
      <app-loading-state label="Loading course details…" />
    } @else if (error()) {
      <div class="alert alert-error">
        <span>{{ error() }}</span>
        <button type="button" (click)="load()">Retry</button>
      </div>
    } @else {
      @if (course(); as c) {
      <section class="page-heading">
        <div>
          <div class="flex-row" style="gap: 10px;">
            <span class="eyebrow">{{ c.category || 'Skillora Course' }}</span>
            <app-status-badge [status]="c.status" />
          </div>
          <h1>{{ c.title }}</h1>
          <p>{{ c.description || 'No description provided for this course.' }}</p>
        </div>
        <div class="heading-actions">
          @if (canManage()) {
            <button type="button" class="btn btn-outline" (click)="showEdit.set(!showEdit())">Edit Course</button>
            <button type="button" class="btn btn-primary" (click)="togglePublish()">
              {{ c.status === 'PUBLISHED' ? 'Unpublish' : 'Publish' }}
            </button>
          }
        </div>
      </section>

      <div class="summary-box" style="grid-template-columns: repeat(4, minmax(0, 1fr));">
        <div class="summary-item"><small>Price</small><b>{{ fmtMoney(c.price, c.currency || 'EUR') }}</b></div>
        <div class="summary-item"><small>Level</small><b>{{ c.level || 'All levels' }}</b></div>
        <div class="summary-item"><small>Lessons</small><b>{{ c.lessons.length }}</b></div>
        <div class="summary-item"><small>Updated</small><b>{{ fmtDate(c.updatedAt || c.createdAt, false) }}</b></div>
      </div>

      @if (showEdit() && canManage()) {
        <form class="form-panel" [formGroup]="courseForm" (ngSubmit)="saveCourse()">
          <h3>Edit course</h3>
          <div class="form-grid">
            <div class="form-field"><label>Title *</label><input type="text" formControlName="title" /></div>
            <div class="form-field"><label>Category</label><input type="text" formControlName="category" /></div>
            <div class="form-field">
              <label>Level</label>
              <select formControlName="level">
                <option value="BEGINNER">Beginner</option>
                <option value="INTERMEDIATE">Intermediate</option>
                <option value="ADVANCED">Advanced</option>
              </select>
            </div>
            <div class="form-field"><label>Price</label><input type="number" min="0" step="0.01" formControlName="price" /></div>
            <div class="form-field">
              <label>Currency</label>
              <select formControlName="currency">
                <option value="EUR">EUR</option>
                <option value="USD">USD</option>
                <option value="TND">TND</option>
              </select>
            </div>
            <div class="form-field full"><label>Description</label><textarea rows="3" formControlName="description"></textarea></div>
          </div>
          <div class="form-actions">
            <button type="button" class="btn btn-quiet" (click)="showEdit.set(false)">Cancel</button>
            <button type="submit" class="btn btn-primary" [disabled]="saving() || courseForm.invalid">Save changes</button>
          </div>
        </form>
      }

      <div class="detail-grid">
        <!-- LESSONS -->
        <section class="panel">
          <div class="panel-head">
            <div>
              <div class="eyebrow">Curriculum</div>
              <h3>Lessons ({{ sortedLessons().length }})</h3>
            </div>
            @if (canManage()) {
              <button type="button" class="btn btn-soft btn-sm" (click)="showLessonForm.set(!showLessonForm())">
                {{ showLessonForm() ? 'Close' : '+ Add Lesson' }}
              </button>
            }
          </div>

          @if (showLessonForm() && canManage()) {
            <form class="form-panel" style="background: var(--surface-alt);" [formGroup]="lessonForm" (ngSubmit)="addLesson()">
              <div class="form-grid">
                <div class="form-field"><label>Lesson title *</label><input type="text" formControlName="title" /></div>
                <div class="form-field"><label>Position *</label><input type="number" min="1" formControlName="position" /></div>
                <div class="form-field full"><label>Content</label><textarea rows="3" formControlName="content"></textarea></div>
              </div>
              <div class="form-actions">
                <button type="button" class="btn btn-quiet btn-sm" (click)="showLessonForm.set(false)">Cancel</button>
                <button type="submit" class="btn btn-primary btn-sm" [disabled]="saving() || lessonForm.invalid">Add Lesson</button>
              </div>
            </form>
          }

          @for (lesson of sortedLessons(); track lesson.id) {
            <div class="lesson-item">
              <div class="flex-between">
                <div class="flex-row" style="gap: 12px;">
                  <span class="lesson-order">{{ lesson.position }}</span>
                  <div>
                    <b style="font-size: 16px;">{{ lesson.title }}</b>
                    @if (lesson.content) {
                      <p class="muted text-sm mt-1">{{ lesson.content }}</p>
                    }
                  </div>
                </div>
                @if (canManage()) {
                  <button type="button" class="action-link danger" (click)="pendingDeleteLesson.set(lesson)">Delete</button>
                }
              </div>
              @if (lesson.resources.length) {
                <div class="flex-row flex-wrap mt-2">
                  @for (res of lesson.resources; track res.id) {
                    <span class="resource-chip">
                      <span>{{ res.type }}</span>
                      <a [href]="res.url" target="_blank" rel="noopener">{{ res.name }} ↗</a>
                      @if (canManage()) {
                        <button type="button" class="action-link danger" style="padding: 2px 4px;" (click)="deleteResource(res.id)">&times;</button>
                      }
                    </span>
                  }
                </div>
              }
            </div>
          } @empty {
            <p class="muted" style="padding: 16px 0;">No lessons have been added to this course yet.</p>
          }
        </section>

        <!-- SIDEBAR: CLASSES & RESOURCES -->
        <div style="display: flex; flex-direction: column; gap: 20px;">
          <section class="panel">
            <div class="panel-head">
              <div>
                <div class="eyebrow">Join this course</div>
                <h3>Available Classes</h3>
              </div>
            </div>
            <div class="mini-list">
              @for (cl of classes(); track cl.id) {
                <div class="mini-row">
                  <div>
                    <b>{{ cl.name }}</b>
                    <small>Capacity: {{ cl.capacity }} · <app-status-badge [status]="cl.status" /></small>
                  </div>
                  <div class="flex-row">
                    @if (auth.role() === 'STUDENT') {
                      @if (enrollmentForClass(cl.id); as enr) {
                        <app-status-badge [status]="enr.status" />
                        @if (enr.status === 'PENDING_PAYMENT') {
                          <a [routerLink]="['/app/payments']" [queryParams]="{ enrollmentId: enr.id }" class="btn btn-primary btn-sm">Pay</a>
                        }
                      } @else {
                        <button type="button" class="btn btn-primary btn-sm" [disabled]="enrolling()" (click)="enroll(cl)">Enroll</button>
                      }
                    }
                    <a [routerLink]="['/app/classes', cl.id]" class="action-link">View</a>
                  </div>
                </div>
              } @empty {
                <p class="muted" style="padding: 10px 0;">No classes are open for this course yet.</p>
              }
            </div>
          </section>

          <section class="panel">
            <div class="panel-head">
              <div>
                <div class="eyebrow">Attachments</div>
                <h3>Course Resources</h3>
              </div>
              @if (canManage()) {
                <button type="button" class="btn btn-soft btn-sm" (click)="showResourceForm.set(!showResourceForm())">
                  {{ showResourceForm() ? 'Close' : '+ Add' }}
                </button>
              }
            </div>

            @if (showResourceForm() && canManage()) {
              <form class="form-panel" style="background: var(--surface-alt); padding: 16px;" [formGroup]="resourceForm" (ngSubmit)="addResource()">
                <div class="form-field mb-2"><label>Name *</label><input type="text" formControlName="name" placeholder="Course Syllabus PDF" /></div>
                <div class="form-field mb-2">
                  <label>Type *</label>
                  <select formControlName="type">
                    <option value="PDF">PDF</option>
                    <option value="VIDEO">VIDEO</option>
                    <option value="DOCUMENT">DOCUMENT</option>
                    <option value="LINK">LINK</option>
                  </select>
                </div>
                <div class="form-field mb-2"><label>URL (or upload file below)</label><input type="url" formControlName="url" placeholder="https://..." /></div>
                <div class="form-field mb-2"><label>Upload file</label><input type="file" (change)="onFileSelected($event)" /></div>
                <div class="form-actions" style="margin-top: 12px;">
                  <button type="submit" class="btn btn-primary btn-sm" [disabled]="saving()">Save resource</button>
                </div>
              </form>
            }

            <div class="flex-row flex-wrap">
              @for (res of c.resources; track res.id) {
                <span class="resource-chip">
                  <span>{{ res.type }}</span>
                  <a [href]="res.url" target="_blank" rel="noopener">{{ res.name }} ↗</a>
                  @if (canManage()) {
                    <button type="button" class="action-link danger" style="padding: 2px 4px;" (click)="deleteResource(res.id)">&times;</button>
                  }
                </span>
              } @empty {
                <p class="muted text-sm">No course-level resources attached yet.</p>
              }
            </div>
          </section>
        </div>
      </div>
    }
    }

    <app-confirm-modal
      [open]="!!pendingDeleteLesson()"
      title="Delete lesson?"
      [message]="'Delete lesson &quot;' + (pendingDeleteLesson()?.title || '') + '&quot;?'"
      confirmLabel="Delete"
      [danger]="true"
      (confirmed)="confirmDeleteLesson()"
      (cancelled)="pendingDeleteLesson.set(null)"
    />
  `
})
export class CourseDetailComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  auth = inject(AuthService);
  private courseApi = inject(CourseService);
  private classApi = inject(ClassService);
  private fb = inject(FormBuilder);
  private toast = inject(ToastService);

  loading = signal(true);
  saving = signal(false);
  enrolling = signal(false);
  error = signal('');
  course = signal<CourseDetail | null>(null);
  classes = signal<Classroom[]>([]);
  myEnrollments = signal<Enrollment[]>([]);
  showEdit = signal(false);
  showLessonForm = signal(false);
  showResourceForm = signal(false);
  pendingDeleteLesson = signal<LessonItem | null>(null);
  selectedFile: File | null = null;

  readonly fmtDate = formatDate;
  readonly fmtMoney = formatMoney;

  canManage = computed(() => this.auth.hasRole('TEACHER', 'ADMIN'));
  sortedLessons = computed(() => [...(this.course()?.lessons ?? [])].sort((a, b) => a.position - b.position));

  courseForm = this.fb.nonNullable.group({
    title: ['', [Validators.required, Validators.maxLength(150)]],
    category: [''],
    level: ['BEGINNER'],
    price: [0, [Validators.min(0)]],
    currency: ['EUR'],
    description: ['']
  });

  lessonForm = this.fb.nonNullable.group({
    title: ['', [Validators.required, Validators.maxLength(150)]],
    position: [1, [Validators.required, Validators.min(1)]],
    content: ['']
  });

  resourceForm = this.fb.nonNullable.group({
    name: ['', Validators.required],
    type: ['LINK' as ResourceType, Validators.required],
    url: ['']
  });

  private courseId = '';

  ngOnInit(): void {
    this.route.paramMap.subscribe(params => {
      this.courseId = params.get('id') ?? '';
      void this.load();
    });
  }

  async load(): Promise<void> {
    this.loading.set(true);
    this.error.set('');
    try {
      const c = await firstValueFrom(this.courseApi.getById(this.courseId));
      this.course.set(c);
      this.courseForm.patchValue({
        title: c.title,
        category: c.category ?? '',
        level: c.level ?? 'BEGINNER',
        price: c.price ?? 0,
        currency: c.currency ?? 'EUR',
        description: c.description ?? ''
      });
      this.lessonForm.patchValue({ position: (c.lessons?.length ?? 0) + 1 });

      const cls = await firstValueFrom(this.classApi.list({ courseId: String(c.id) }));
      this.classes.set(cls ?? []);

      if (this.auth.role() === 'STUDENT' && this.auth.user()?.id) {
        const enr = await firstValueFrom(this.classApi.getStudentEnrollments(this.auth.user()!.id));
        this.myEnrollments.set(enr ?? []);
      }
    } catch (err) {
      this.error.set(extractErrorMessage(err, 'Could not load course details.'));
    } finally {
      this.loading.set(false);
    }
  }

  enrollmentForClass(classId: number): Enrollment | undefined {
    return this.myEnrollments().find(e => e.classroomId === classId && e.status !== 'CANCELLED');
  }

  async saveCourse(): Promise<void> {
    const c = this.course();
    if (!c || this.courseForm.invalid) return;
    this.saving.set(true);
    try {
      const updated = await firstValueFrom(this.courseApi.update(c.id, { ...this.courseForm.getRawValue(), status: c.status }));
      this.course.set(updated);
      this.showEdit.set(false);
      this.toast.success('Course updated.');
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not update course.'));
    } finally {
      this.saving.set(false);
    }
  }

  async togglePublish(): Promise<void> {
    const c = this.course();
    if (!c) return;
    try {
      const updated = c.status === 'PUBLISHED'
        ? await firstValueFrom(this.courseApi.unpublish(c.id))
        : await firstValueFrom(this.courseApi.publish(c.id));
      this.course.set(updated);
      this.toast.success(`Course status is now ${updated.status}.`);
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not update status.'));
    }
  }

  async addLesson(): Promise<void> {
    const c = this.course();
    if (!c || this.lessonForm.invalid) return;
    this.saving.set(true);
    try {
      await firstValueFrom(this.courseApi.addLesson(c.id, this.lessonForm.getRawValue()));
      this.showLessonForm.set(false);
      this.lessonForm.reset({ title: '', content: '', position: this.sortedLessons().length + 2 });
      this.toast.success('Lesson added.');
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not add lesson.'));
    } finally {
      this.saving.set(false);
    }
  }

  async confirmDeleteLesson(): Promise<void> {
    const lesson = this.pendingDeleteLesson();
    if (!lesson) return;
    try {
      await firstValueFrom(this.courseApi.deleteLesson(lesson.id));
      this.pendingDeleteLesson.set(null);
      this.toast.success('Lesson deleted.');
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not delete lesson.'));
    }
  }

  onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    this.selectedFile = input.files?.[0] ?? null;
  }

  async addResource(): Promise<void> {
    const c = this.course();
    if (!c) return;
    const raw = this.resourceForm.getRawValue();
    this.saving.set(true);
    try {
      if (this.selectedFile) {
        await firstValueFrom(this.courseApi.uploadCourseResource(c.id, this.selectedFile, raw.name || undefined, raw.type));
      } else {
        if (!raw.name || !raw.url) {
          this.toast.error('Provide a resource name and URL, or choose a file to upload.');
          return;
        }
        await firstValueFrom(this.courseApi.addCourseResource(c.id, { name: raw.name, type: raw.type, url: raw.url, courseId: c.id }));
      }
      this.selectedFile = null;
      this.resourceForm.reset({ name: '', type: 'LINK', url: '' });
      this.showResourceForm.set(false);
      this.toast.success('Resource added.');
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not add resource.'));
    } finally {
      this.saving.set(false);
    }
  }

  async deleteResource(resourceId: number): Promise<void> {
    try {
      await firstValueFrom(this.courseApi.deleteResource(resourceId));
      this.toast.success('Resource removed.');
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not remove resource.'));
    }
  }

  async enroll(cl: Classroom): Promise<void> {
    this.enrolling.set(true);
    try {
      const enrollment = await firstValueFrom(this.classApi.enroll(cl.id));
      this.toast.success(`Enrolled in "${cl.name}" (status: ${enrollment.status}). Proceeding to payment…`);
      await this.router.navigate(['/app/payments'], { queryParams: { enrollmentId: enrollment.id } });
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Enrollment failed.'));
    } finally {
      this.enrolling.set(false);
    }
  }
}
