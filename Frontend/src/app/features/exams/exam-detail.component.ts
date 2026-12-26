import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { ExamService } from '../../core/services/exam.service';
import { ToastService } from '../../core/services/toast.service';
import { Exam, ExamQuestion } from '../../core/models/models';
import { extractErrorMessage, formatDate } from '../../core/utils/format';
import { StatusBadgeComponent } from '../../shared/components/status-badge.component';
import { LoadingStateComponent } from '../../shared/components/loading-state.component';
import { ConfirmModalComponent } from '../../shared/components/confirm-modal.component';

@Component({
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, StatusBadgeComponent, LoadingStateComponent, ConfirmModalComponent],
  template: `
    <a routerLink="/app/exams" class="back-link">← Back to exams</a>

    @if (loading()) {
      <app-loading-state label="Loading exam details…" />
    } @else if (error()) {
      <div class="alert alert-error"><span>{{ error() }}</span><button type="button" (click)="load()">Retry</button></div>
    } @else {
      @if (exam(); as ex) {
      <section class="page-heading">
        <div>
          <div class="flex-row">
            <span class="eyebrow">Exam</span>
            <app-status-badge [status]="ex.statut" />
          </div>
          <h1>{{ ex.titre }}</h1>
          <p>{{ ex.description || 'Assessment details and schedule.' }}</p>
        </div>
        <div class="heading-actions">
          @if (canManage() && ex.statut === 'BROUILLON') {
            <button type="button" class="btn btn-primary" (click)="publishExam()">Publish Exam</button>
          }
          @if (canManage()) {
            <button type="button" class="btn btn-soft" (click)="showQForm.set(!showQForm())">
              {{ showQForm() ? 'Close Form' : '+ Add Question' }}
            </button>
          }
        </div>
      </section>

      <div class="summary-box" style="grid-template-columns: repeat(4, minmax(0, 1fr));">
        <div class="summary-item"><small>Scheduled Date</small><b>{{ fmtDate(ex.dateExamen) }}</b></div>
        <div class="summary-item"><small>Duration</small><b>{{ ex.duree }} minutes</b></div>
        <div class="summary-item"><small>Total Points</small><b>{{ ex.noteTotale }} pts</b></div>
        <div class="summary-item"><small>Course ID</small><b>#{{ ex.courseId }}</b></div>
      </div>

      @if (!canManage()) {
        <div class="info-banner warning">
          <div>
            <b>Online exam taking and grading are not yet supported by the backend</b>
            <p>
              The current <code>examen-service</code> provides exam schedules and question definitions only — it does not expose endpoints for starting attempts, submitting student answers, or viewing grades.
              Correct answers are intentionally hidden from students in the interface.
            </p>
          </div>
        </div>
      }

      @if (showQForm() && canManage()) {
        <form class="form-panel" [formGroup]="qForm" (ngSubmit)="saveQuestion()">
          <h3>{{ editingQuestionId() ? 'Edit question' : 'Add a question' }}</h3>
          <div class="form-grid">
            <div class="form-field full"><label>Question prompt *</label><textarea rows="2" formControlName="enonce"></textarea></div>
            <div class="form-field">
              <label>Type *</label>
              <select formControlName="typeQuestion">
                <option value="QCM">Multiple Choice (QCM)</option>
                <option value="VRAI_FAUX">True / False</option>
              </select>
            </div>
            <div class="form-field"><label>Points *</label><input type="number" min="0.5" step="0.5" formControlName="points" /></div>
            <div class="form-field"><label>Option A *</label><input type="text" formControlName="optionA" /></div>
            <div class="form-field"><label>Option B *</label><input type="text" formControlName="optionB" /></div>
            <div class="form-field"><label>Option C</label><input type="text" formControlName="optionC" /></div>
            <div class="form-field"><label>Option D</label><input type="text" formControlName="optionD" /></div>
            <div class="form-field">
              <label>Correct answer *</label>
              <select formControlName="bonneReponse">
                <option value="A">A</option>
                <option value="B">B</option>
                <option value="C">C</option>
                <option value="D">D</option>
              </select>
            </div>
          </div>
          <div class="form-actions">
            <button type="button" class="btn btn-quiet" (click)="cancelEdit()">Cancel</button>
            <button type="submit" class="btn btn-primary" [disabled]="saving() || qForm.invalid">
              {{ saving() ? 'Saving…' : 'Save Question' }}
            </button>
          </div>
        </form>
      }

      @if (canManage()) {
        <section class="panel">
          <div class="panel-head">
            <div><div class="eyebrow">Question Bank</div><h3>Questions ({{ questions().length }})</h3></div>
          </div>
          @for (q of questions(); track q.id; let i = $index) {
            <div class="lesson-item">
              <div class="flex-between">
                <div class="flex-row" style="gap: 12px;">
                  <span class="lesson-order">{{ i + 1 }}</span>
                  <div>
                    <b style="font-size: 16px;">{{ q.enonce }}</b>
                    <div class="muted text-sm">{{ q.typeQuestion }} · {{ q.points }} pt(s)</div>
                  </div>
                </div>
                <div class="flex-row">
                  <button type="button" class="action-link" (click)="editQuestion(q)">Edit</button>
                  <button type="button" class="action-link danger" (click)="pendingDelete.set(q)">Delete</button>
                </div>
              </div>
              <div class="option-grid">
                <div class="option-item" [class.correct]="q.bonneReponse === 'A'"><b>A.</b> {{ q.optionA }}</div>
                <div class="option-item" [class.correct]="q.bonneReponse === 'B'"><b>B.</b> {{ q.optionB }}</div>
                @if (q.optionC) { <div class="option-item" [class.correct]="q.bonneReponse === 'C'"><b>C.</b> {{ q.optionC }}</div> }
                @if (q.optionD) { <div class="option-item" [class.correct]="q.bonneReponse === 'D'"><b>D.</b> {{ q.optionD }}</div> }
              </div>
            </div>
          } @empty {
            <p class="muted" style="padding: 16px 0;">No questions added yet. Add questions before publishing the exam.</p>
          }
        </section>
      } @else {
        <section class="panel">
          <div class="panel-head"><div><div class="eyebrow">Overview</div><h3>Exam Readiness</h3></div></div>
          <p class="muted" style="font-size: 15px; line-height: 1.7;">
            This exam is scheduled for <strong>{{ fmtDate(ex.dateExamen) }}</strong> and lasts <strong>{{ ex.duree }} minutes</strong> for a total of <strong>{{ ex.noteTotale }} points</strong>.
            Check back once online exam submission and grading endpoints are enabled on the platform.
          </p>
        </section>
      }
    }
    }

    <app-confirm-modal
      [open]="!!pendingDelete()"
      title="Delete question?"
      message="Remove this question from the exam?"
      confirmLabel="Delete"
      [danger]="true"
      (confirmed)="confirmDelete()"
      (cancelled)="pendingDelete.set(null)"
    />
  `
})
export class ExamDetailComponent implements OnInit {
  private route = inject(ActivatedRoute);
  auth = inject(AuthService);
  private examApi = inject(ExamService);
  private fb = inject(FormBuilder);
  private toast = inject(ToastService);

  loading = signal(true);
  saving = signal(false);
  error = signal('');
  exam = signal<Exam | null>(null);
  questions = signal<ExamQuestion[]>([]);
  showQForm = signal(false);
  editingQuestionId = signal<string | null>(null);
  pendingDelete = signal<ExamQuestion | null>(null);

  readonly fmtDate = formatDate;
  canManage = computed(() => this.auth.hasRole('TEACHER', 'ADMIN'));

  qForm = this.fb.nonNullable.group({
    enonce: ['', Validators.required],
    typeQuestion: ['QCM', Validators.required],
    optionA: ['', Validators.required],
    optionB: ['', Validators.required],
    optionC: [''],
    optionD: [''],
    bonneReponse: ['A' as 'A' | 'B' | 'C' | 'D', Validators.required],
    points: [2, [Validators.required, Validators.min(0.5)]]
  });

  private examId = '';

  ngOnInit(): void {
    this.route.paramMap.subscribe(params => {
      this.examId = params.get('id') ?? '';
      void this.load();
    });
  }

  async load(): Promise<void> {
    this.loading.set(true);
    this.error.set('');
    try {
      const ex = await firstValueFrom(this.examApi.getById(this.examId));
      this.exam.set(ex);
      if (this.canManage()) {
        const qs = await firstValueFrom(this.examApi.listQuestions(this.examId));
        this.questions.set(qs ?? []);
      }
    } catch (err) {
      this.error.set(extractErrorMessage(err, 'Could not load exam.'));
    } finally {
      this.loading.set(false);
    }
  }

  async publishExam(): Promise<void> {
    try {
      const updated = await firstValueFrom(this.examApi.publish(this.examId));
      this.exam.set(updated);
      this.toast.success('Exam published.');
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not publish exam.'));
    }
  }

  editQuestion(q: ExamQuestion): void {
    this.editingQuestionId.set(q.id);
    this.qForm.patchValue({
      enonce: q.enonce,
      typeQuestion: q.typeQuestion,
      optionA: q.optionA,
      optionB: q.optionB,
      optionC: q.optionC ?? '',
      optionD: q.optionD ?? '',
      bonneReponse: q.bonneReponse ?? 'A',
      points: q.points
    });
    this.showQForm.set(true);
  }

  cancelEdit(): void {
    this.editingQuestionId.set(null);
    this.showQForm.set(false);
    this.qForm.reset({ enonce: '', typeQuestion: 'QCM', optionA: '', optionB: '', optionC: '', optionD: '', bonneReponse: 'A', points: 2 });
  }

  async saveQuestion(): Promise<void> {
    if (this.qForm.invalid) return;
    this.saving.set(true);
    try {
      const raw = this.qForm.getRawValue();
      const payload = { ...raw, optionC: raw.optionC || undefined, optionD: raw.optionD || undefined };
      const editId = this.editingQuestionId();
      if (editId) {
        await firstValueFrom(this.examApi.updateQuestion(editId, payload));
        this.toast.success('Question updated.');
      } else {
        await firstValueFrom(this.examApi.addQuestion(this.examId, payload));
        this.toast.success('Question added.');
      }
      this.cancelEdit();
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not save question.'));
    } finally {
      this.saving.set(false);
    }
  }

  async confirmDelete(): Promise<void> {
    const q = this.pendingDelete();
    if (!q) return;
    try {
      await firstValueFrom(this.examApi.deleteQuestion(q.id));
      this.pendingDelete.set(null);
      this.toast.success('Question deleted.');
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not delete question.'));
    }
  }
}
