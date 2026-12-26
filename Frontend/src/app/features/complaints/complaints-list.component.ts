import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { ComplaintService } from '../../core/services/complaint.service';
import { ToastService } from '../../core/services/toast.service';
import {
  Complaint,
  ComplaintCategory,
  ComplaintStats,
  ComplaintStatus
} from '../../core/models/models';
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
        <div class="eyebrow">Support Center</div>
        <h1>{{ isAdmin() ? 'Complaints Management' : 'Support & Complaints' }}</h1>
        <p>{{ isAdmin() ? 'Assign tickets, update statuses, review statistics, and manage categories.' : 'Submit a ticket or track responses from our support team.' }}</p>
      </div>
      <div class="heading-actions">
        @if (isAdmin()) {
          <button type="button" class="btn btn-outline" (click)="showCatForm.set(!showCatForm())">
            {{ showCatForm() ? 'Close' : '+ Category' }}
          </button>
        } @else {
          <button type="button" class="btn btn-primary" (click)="showForm.set(!showForm())">
            {{ showForm() ? 'Close Form' : '+ New Ticket' }}
          </button>
        }
      </div>
    </section>

    @if (isAdmin() && stats(); as st) {
      <div class="stat-grid">
        <article class="stat-card">
          <div class="stat-top"><span class="stat-label">Total Tickets</span><span class="stat-icon lavender">🛟</span></div>
          <div class="stat-value">{{ st.total }}</div>
        </article>
        <article class="stat-card">
          <div class="stat-top"><span class="stat-label">Open</span><span class="stat-icon butter">●</span></div>
          <div class="stat-value">{{ st.byStatus['OPEN'] || 0 }}</div>
        </article>
        <article class="stat-card">
          <div class="stat-top"><span class="stat-label">In Progress</span><span class="stat-icon sky">◔</span></div>
          <div class="stat-value">{{ st.byStatus['IN_PROGRESS'] || 0 }}</div>
        </article>
        <article class="stat-card">
          <div class="stat-top"><span class="stat-label">Accepted / Rejected</span><span class="stat-icon mint">✓</span></div>
          <div class="stat-value">{{ (st.byStatus['ACCEPTED'] || 0) + (st.byStatus['REJECTED'] || 0) }}</div>
        </article>
      </div>
    }

    @if (showCatForm() && isAdmin()) {
      <form class="form-panel" [formGroup]="catForm" (ngSubmit)="createCategory()">
        <h3>Add a complaint category</h3>
        <div class="form-grid">
          <div class="form-field full"><label>Category label *</label><input type="text" formControlName="name" placeholder="e.g. BILLING" /></div>
        </div>
        <div class="form-actions">
          <button type="button" class="btn btn-quiet" (click)="showCatForm.set(false)">Cancel</button>
          <button type="submit" class="btn btn-primary" [disabled]="saving() || catForm.invalid">Add Category</button>
        </div>
      </form>
    }

    @if (showForm() && !isAdmin()) {
      <form class="form-panel" [formGroup]="form" (ngSubmit)="createComplaint()">
        <h3>Submit a support ticket</h3>
        <div class="form-grid">
          <div class="form-field"><label>Subject *</label><input type="text" formControlName="subject" placeholder="Briefly describe the issue" /></div>
          <div class="form-field">
            <label>Category *</label>
            <select formControlName="categoryId">
              <option value="">Choose a category…</option>
              @for (cat of categories(); track cat.id) {
                <option [value]="cat.id">{{ cat.libelle }}</option>
              }
            </select>
          </div>
          <div class="form-field">
            <label>Related Course ID (optional)</label>
            <input type="number" min="1" formControlName="courseId" placeholder="Leave blank if payment-related" />
          </div>
          <div class="form-field">
            <label>Related Payment ID (optional)</label>
            <input type="number" min="1" formControlName="paymentId" placeholder="Leave blank if course-related" />
          </div>
          <div class="form-field full">
            <label>Description *</label>
            <textarea rows="4" formControlName="description" placeholder="Include relevant details so we can help quickly…"></textarea>
          </div>
        </div>
        <p class="field-hint mt-1">You can link a ticket to either a Course ID or a Payment ID (not both).</p>
        <div class="form-actions">
          <button type="button" class="btn btn-quiet" (click)="showForm.set(false)">Cancel</button>
          <button type="submit" class="btn btn-primary" [disabled]="saving() || form.invalid">Submit Ticket</button>
        </div>
      </form>
    }

    <div class="toolbar">
      @if (isAdmin()) {
        <div class="search-box">
          <span>⌕</span>
          <input type="text" [value]="search()" (input)="search.set($any($event.target).value)" (keyup.enter)="load()" placeholder="Search by subject…" />
        </div>
        <select [value]="categoryFilter()" (change)="categoryFilter.set($any($event.target).value); load()">
          <option value="">All categories</option>
          @for (cat of categories(); track cat.id) {
            <option [value]="cat.id">{{ cat.libelle }}</option>
          }
        </select>
      }
      <select [value]="statusFilter()" (change)="statusFilter.set($any($event.target).value); load()">
        <option value="">All statuses</option>
        <option value="OPEN">Open</option>
        <option value="IN_PROGRESS">In Progress</option>
        <option value="ACCEPTED">Accepted</option>
        <option value="REJECTED">Rejected</option>
      </select>
      <button type="button" class="btn btn-outline" (click)="load()">Apply</button>
    </div>

    @if (error()) {
      <div class="alert alert-error"><span>{{ error() }}</span><button type="button" (click)="load()">Retry</button></div>
    }

    @if (loading()) {
      <app-loading-state label="Loading support tickets…" />
    } @else {
      <div class="panel">
        <div class="panel-head">
          <div><div class="eyebrow">Tickets</div><h3>{{ isAdmin() ? 'All Complaints' : 'Your Complaints' }}</h3></div>
          <span class="count-chip">{{ complaints().length }} ticket(s)</span>
        </div>

        @if (complaints().length) {
          <div class="table-wrap">
            <table class="clean-table">
              <thead>
                <tr>
                  <th>Ticket</th>
                  <th>Category</th>
                  <th>Reference</th>
                  <th>Created</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                @for (item of complaints(); track item.id) {
                  <tr>
                    <td>
                      <span class="cell-primary">{{ item.subject }}</span>
                      <span class="cell-sub">{{ item.description.length > 90 ? item.description.slice(0, 90) + '…' : item.description }}</span>
                    </td>
                    <td>{{ item.category }}</td>
                    <td><span class="mono">{{ item.reference }}</span></td>
                    <td>{{ fmtDate(item.createdAt, false) }}</td>
                    <td><app-status-badge [status]="item.status" /></td>
                    <td>
                      <div class="table-actions">
                        <a [routerLink]="['/app/complaints', item.id]" class="action-link">View →</a>
                        @if (isAdmin() && item.status !== 'ACCEPTED' && item.status !== 'REJECTED') {
                          <button type="button" class="action-link" (click)="assign(item)">Assign to me</button>
                        }
                        @if (isAdmin() || item.status === 'OPEN') {
                          <button type="button" class="action-link danger" (click)="pendingDelete.set(item)">Delete</button>
                        }
                      </div>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        } @else {
          <app-empty-state icon="🛟" title="No support tickets" message="All clear for now. Tickets submitted will appear here." />
        }
      </div>
    }

    <app-confirm-modal
      [open]="!!pendingDelete()"
      title="Delete ticket?"
      [message]="'Delete ticket ' + (pendingDelete()?.reference || '') + '?'"
      confirmLabel="Delete"
      [danger]="true"
      (confirmed)="confirmDelete()"
      (cancelled)="pendingDelete.set(null)"
    />
  `
})
export class ComplaintsListComponent implements OnInit {
  auth = inject(AuthService);
  private complaintApi = inject(ComplaintService);
  private fb = inject(FormBuilder);
  private toast = inject(ToastService);

  loading = signal(true);
  saving = signal(false);
  error = signal('');
  complaints = signal<Complaint[]>([]);
  categories = signal<ComplaintCategory[]>([]);
  stats = signal<ComplaintStats | null>(null);

  search = signal('');
  statusFilter = signal<ComplaintStatus | ''>('');
  categoryFilter = signal('');
  showForm = signal(false);
  showCatForm = signal(false);
  pendingDelete = signal<Complaint | null>(null);

  readonly fmtDate = formatDate;
  isAdmin = computed(() => this.auth.role() === 'ADMIN');

  form = this.fb.group({
    subject: ['', [Validators.required, Validators.maxLength(150)]],
    categoryId: ['', Validators.required],
    courseId: [null as number | null],
    paymentId: [null as number | null],
    description: ['', Validators.required]
  });

  catForm = this.fb.nonNullable.group({
    name: ['', Validators.required]
  });

  ngOnInit(): void {
    void this.load();
  }

  async load(): Promise<void> {
    this.loading.set(true);
    this.error.set('');
    try {
      const cats = await firstValueFrom(this.complaintApi.getCategories()).catch(() => [] as ComplaintCategory[]);
      this.categories.set(cats ?? []);

      if (this.isAdmin()) {
        const [list, stats] = await Promise.all([
          firstValueFrom(
            this.complaintApi.listAdmin({
              status: this.statusFilter(),
              categoryId: this.categoryFilter() || undefined,
              q: this.search() || undefined
            })
          ),
          firstValueFrom(this.complaintApi.getStats()).catch(() => null)
        ]);
        this.complaints.set(list ?? []);
        this.stats.set(stats);
      } else {
        const list = await firstValueFrom(this.complaintApi.listMine(this.statusFilter()));
        this.complaints.set(list ?? []);
      }
    } catch (err) {
      this.error.set(extractErrorMessage(err, 'Could not load complaints.'));
    } finally {
      this.loading.set(false);
    }
  }

  async createCategory(): Promise<void> {
    if (this.catForm.invalid) return;
    this.saving.set(true);
    try {
      await firstValueFrom(this.complaintApi.createCategory(this.catForm.getRawValue().name));
      this.catForm.reset();
      this.showCatForm.set(false);
      this.toast.success('Category added.');
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not add category.'));
    } finally {
      this.saving.set(false);
    }
  }

  async createComplaint(): Promise<void> {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const raw = this.form.getRawValue();
    if (raw.courseId && raw.paymentId) {
      this.toast.error('Please provide either a Course ID or a Payment ID, not both.');
      return;
    }
    this.saving.set(true);
    try {
      await firstValueFrom(
        this.complaintApi.create({
          subject: raw.subject ?? '',
          description: raw.description ?? '',
          categoryId: raw.categoryId ?? '',
          courseId: raw.courseId ? Number(raw.courseId) : null,
          paymentId: raw.paymentId ? Number(raw.paymentId) : null
        })
      );
      this.form.reset();
      this.showForm.set(false);
      this.toast.success('Support ticket submitted.');
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not submit ticket.'));
    } finally {
      this.saving.set(false);
    }
  }

  async assign(item: Complaint): Promise<void> {
    try {
      await firstValueFrom(this.complaintApi.assign(item.id));
      this.toast.success(`Ticket ${item.reference} assigned to you.`);
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not assign ticket.'));
    }
  }

  async confirmDelete(): Promise<void> {
    const item = this.pendingDelete();
    if (!item) return;
    try {
      await firstValueFrom(this.complaintApi.delete(item.id));
      this.pendingDelete.set(null);
      this.toast.success('Ticket deleted.');
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not delete ticket.'));
    }
  }
}
