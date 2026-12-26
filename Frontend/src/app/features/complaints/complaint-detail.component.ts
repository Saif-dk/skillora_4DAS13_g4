import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { ComplaintService } from '../../core/services/complaint.service';
import { ToastService } from '../../core/services/toast.service';
import { Complaint, ComplaintReply } from '../../core/models/models';
import { extractErrorMessage, formatDate } from '../../core/utils/format';
import { StatusBadgeComponent } from '../../shared/components/status-badge.component';
import { LoadingStateComponent } from '../../shared/components/loading-state.component';
import { ConfirmModalComponent } from '../../shared/components/confirm-modal.component';

@Component({
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, StatusBadgeComponent, LoadingStateComponent, ConfirmModalComponent],
  template: `
    <a routerLink="/app/complaints" class="back-link">← Back to tickets</a>

    @if (loading()) {
      <app-loading-state label="Loading ticket…" />
    } @else if (error()) {
      <div class="alert alert-error"><span>{{ error() }}</span><button type="button" (click)="load()">Retry</button></div>
    } @else {
      @if (complaint(); as c) {
      <section class="page-heading">
        <div>
          <div class="flex-row">
            <span class="eyebrow mono">{{ c.reference }}</span>
            <app-status-badge [status]="c.status" />
          </div>
          <h1>{{ c.subject }}</h1>
          <p>{{ c.category }} · Submitted {{ fmtDate(c.createdAt) }}</p>
        </div>
        <div class="heading-actions">
          @if (isAdmin() && !isClosed()) {
            <button type="button" class="btn btn-outline" (click)="assign()">Assign to Me</button>
            <button type="button" class="btn btn-success" (click)="setStatus('ACCEPTED')">Accept</button>
            <button type="button" class="btn btn-danger" (click)="setStatus('REJECTED')">Reject</button>
          }
          @if (isAdmin() || c.status === 'OPEN') {
            <button type="button" class="btn btn-danger" (click)="deleteOpen.set(true)">Delete</button>
          }
        </div>
      </section>

      <div class="detail-grid">
        <section class="panel">
          <div class="panel-head"><div><div class="eyebrow">Conversation</div><h3>Details & Replies</h3></div></div>
          <p style="font-size: 15.5px; line-height: 1.7; color: var(--ink-secondary); margin-bottom: 24px; white-space: pre-line;">{{ c.description }}</p>

          <div style="border-top: 1px solid var(--line); padding-top: 20px; display: flex; flex-direction: column; gap: 12px; margin-bottom: 20px;">
            @for (r of c.replies ?? []; track r.id) {
              <div class="reply-card" [class.admin-reply]="r.senderRole === 'ADMIN'">
                <div class="flex-between" style="margin-bottom: 6px;">
                  <div class="forum-meta">
                    <b>{{ r.senderRole === 'ADMIN' ? 'Support Admin' : r.senderRole }}</b>
                    <span>·</span>
                    <span>{{ fmtDate(r.createdAt) }}</span>
                  </div>
                  @if (isAdmin() || r.senderId === auth.user()?.id) {
                    <button type="button" class="action-link danger" (click)="deleteReply(r)">Delete</button>
                  }
                </div>
                <p style="font-size: 15px; line-height: 1.6; white-space: pre-line;">{{ r.content }}</p>
              </div>
            } @empty {
              <p class="muted">No replies yet.</p>
            }
          </div>

          @if (!isClosed()) {
            <form [formGroup]="replyForm" (ngSubmit)="addReply()">
              <div class="form-field">
                <label for="reply">Write a reply</label>
                <textarea id="reply" rows="3" formControlName="content" placeholder="Type your message…"></textarea>
              </div>
              <div class="form-actions">
                <button type="submit" class="btn btn-primary" [disabled]="saving() || replyForm.invalid">
                  {{ saving() ? 'Sending…' : 'Send Reply' }}
                </button>
              </div>
            </form>
          } @else {
            <div class="info-banner" style="margin-bottom: 0;">
              <div><b>This ticket is closed ({{ c.status }})</b><p>No further replies can be added to resolved tickets.</p></div>
            </div>
          }
        </section>

        <aside class="panel">
          <div class="panel-head"><div><div class="eyebrow">Metadata</div><h3>Ticket Info</h3></div></div>
          <div class="summary-box" style="grid-template-columns: 1fr; margin-bottom: 0;">
            <div class="summary-item"><small>Reference</small><b class="mono">{{ c.reference }}</b></div>
            <div class="summary-item"><small>Category</small><b>{{ c.category }}</b></div>
            <div class="summary-item"><small>Status</small><app-status-badge [status]="c.status" /></div>
            <div class="summary-item"><small>Assigned Admin</small><b class="mono">{{ c.assignedAdminId || 'Unassigned' }}</b></div>
            @if (c.courseId) { <div class="summary-item"><small>Course ID</small><b>#{{ c.courseId }}</b></div> }
            @if (c.paymentId) {
              <div class="summary-item">
                <small>Payment ID</small>
                <b><a [routerLink]="['/app/payments', c.paymentId]" class="text-link">#{{ c.paymentId }} →</a></b>
              </div>
            }
          </div>
        </aside>
      </div>
    }
    }

    <app-confirm-modal
      [open]="deleteOpen()"
      title="Delete ticket?"
      message="This will permanently delete this support ticket and its replies."
      confirmLabel="Delete"
      [danger]="true"
      (confirmed)="confirmDelete()"
      (cancelled)="deleteOpen.set(false)"
    />
  `
})
export class ComplaintDetailComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  auth = inject(AuthService);
  private complaintApi = inject(ComplaintService);
  private fb = inject(FormBuilder);
  private toast = inject(ToastService);

  loading = signal(true);
  saving = signal(false);
  error = signal('');
  complaint = signal<Complaint | null>(null);
  deleteOpen = signal(false);

  readonly fmtDate = formatDate;
  isAdmin = computed(() => this.auth.role() === 'ADMIN');
  isClosed = computed(() => {
    const s = this.complaint()?.status;
    return s === 'ACCEPTED' || s === 'REJECTED';
  });

  replyForm = this.fb.nonNullable.group({
    content: ['', Validators.required]
  });

  private complaintId = '';

  ngOnInit(): void {
    this.route.paramMap.subscribe(params => {
      this.complaintId = params.get('id') ?? '';
      void this.load();
    });
  }

  async load(): Promise<void> {
    this.loading.set(true);
    this.error.set('');
    try {
      const c = await firstValueFrom(this.complaintApi.getById(this.complaintId));
      this.complaint.set(c);
    } catch (err) {
      this.error.set(extractErrorMessage(err, 'Could not load ticket.'));
    } finally {
      this.loading.set(false);
    }
  }

  async assign(): Promise<void> {
    try {
      const c = await firstValueFrom(this.complaintApi.assign(this.complaintId));
      this.complaint.set(c);
      this.toast.success('Ticket assigned to you.');
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not assign ticket.'));
    }
  }

  async setStatus(status: 'IN_PROGRESS' | 'ACCEPTED' | 'REJECTED'): Promise<void> {
    try {
      const c = await firstValueFrom(this.complaintApi.updateStatus(this.complaintId, status));
      this.complaint.set(c);
      this.toast.success(`Ticket marked as ${status}.`);
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not update status.'));
    }
  }

  async addReply(): Promise<void> {
    if (this.replyForm.invalid) return;
    this.saving.set(true);
    try {
      await firstValueFrom(this.complaintApi.addReply(this.complaintId, this.replyForm.getRawValue().content));
      this.replyForm.reset();
      this.toast.success('Reply sent.');
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not send reply.'));
    } finally {
      this.saving.set(false);
    }
  }

  async deleteReply(r: ComplaintReply): Promise<void> {
    try {
      await firstValueFrom(this.complaintApi.deleteReply(this.complaintId, r.id));
      this.toast.success('Reply deleted.');
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not delete reply.'));
    }
  }

  async confirmDelete(): Promise<void> {
    try {
      await firstValueFrom(this.complaintApi.delete(this.complaintId));
      this.deleteOpen.set(false);
      this.toast.success('Ticket deleted.');
      await this.router.navigate(['/app/complaints']);
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not delete ticket.'));
    }
  }
}
