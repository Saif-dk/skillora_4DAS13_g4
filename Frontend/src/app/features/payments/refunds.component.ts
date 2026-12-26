import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { PaymentService } from '../../core/services/payment.service';
import { ToastService } from '../../core/services/toast.service';
import { RefundRecord, RefundStatus } from '../../core/models/models';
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
        <div class="eyebrow">Administrator Operations</div>
        <h1>Refund Requests</h1>
        <p>Review student refund requests and approve or reject them with an audit note.</p>
      </div>
      <div class="heading-actions">
        <button type="button" class="btn btn-outline" (click)="load(page())">Refresh</button>
      </div>
    </section>

    <div class="toolbar">
      <select [value]="statusFilter()" (change)="statusFilter.set($any($event.target).value); load(0)">
        <option value="">All statuses</option>
        <option value="REQUESTED">Requested</option>
        <option value="COMPLETED">Completed</option>
        <option value="REJECTED">Rejected</option>
        <option value="FAILED">Failed</option>
      </select>
    </div>

    @if (error()) {
      <div class="alert alert-error"><span>{{ error() }}</span><button type="button" (click)="load(page())">Retry</button></div>
    }

    @if (loading()) {
      <app-loading-state label="Loading refund requests…" />
    } @else {
      <div class="panel">
        <div class="panel-head">
          <div><div class="eyebrow">Queue</div><h3>Refund Requests</h3></div>
          <span class="count-chip">{{ totalElements() }} request(s)</span>
        </div>

        @if (refunds().length) {
          <div class="table-wrap">
            <table class="clean-table">
              <thead>
                <tr>
                  <th>Request</th>
                  <th>Payment</th>
                  <th>Amount</th>
                  <th>Reason</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                @for (r of refunds(); track r.id) {
                  <tr>
                    <td>
                      <span class="cell-primary">#{{ r.id }}</span>
                      <span class="cell-sub">{{ fmtDate(r.requestedAt) }}</span>
                    </td>
                    <td><a [routerLink]="['/app/payments', r.paymentId]" class="text-link">#{{ r.paymentId }} →</a></td>
                    <td><b>{{ r.amount.toFixed(2) }}</b></td>
                    <td>
                      <span>{{ r.reason }}</span>
                      @if (r.decisionReason) {
                        <span class="cell-sub" style="color: var(--rose-ink);">Note: {{ r.decisionReason }}</span>
                      }
                    </td>
                    <td><app-status-badge [status]="r.status" /></td>
                    <td>
                      @if (r.status === 'REQUESTED') {
                        <div class="table-actions">
                          <button type="button" class="btn btn-success btn-sm" (click)="pendingApprove.set(r)">Approve</button>
                          <button type="button" class="btn btn-danger btn-sm" (click)="openReject(r)">Reject</button>
                        </div>
                      } @else {
                        <span class="muted text-sm">Decided {{ fmtDate(r.decidedAt, false) }}</span>
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        } @else {
          <app-empty-state icon="↩️" title="No refund requests" message="There are no refund requests matching your filter." />
        }
      </div>
    }

    <app-confirm-modal
      [open]="!!pendingApprove()"
      title="Approve refund request?"
      [message]="'Approve refund #' + (pendingApprove()?.id || '') + ' for payment #' + (pendingApprove()?.paymentId || '') + '?'"
      confirmLabel="Approve Refund"
      [busy]="deciding()"
      (confirmed)="confirmApprove()"
      (cancelled)="pendingApprove.set(null)"
    />

    @if (pendingReject(); as r) {
      <div class="modal-backdrop" (click)="pendingReject.set(null)">
        <div class="modal-card" (click)="$event.stopPropagation()">
          <div class="modal-header">
            <h2>Reject refund #{{ r.id }}</h2>
            <button type="button" class="modal-close" (click)="pendingReject.set(null)">&times;</button>
          </div>
          <form [formGroup]="rejectForm" (ngSubmit)="confirmReject()">
            <div class="form-field">
              <label>Rejection reason *</label>
              <textarea rows="3" formControlName="reason" placeholder="Explain why this refund request is declined…"></textarea>
            </div>
            <div class="form-actions">
              <button type="button" class="btn btn-outline" (click)="pendingReject.set(null)">Cancel</button>
              <button type="submit" class="btn btn-danger-solid" [disabled]="deciding() || rejectForm.invalid">Reject</button>
            </div>
          </form>
        </div>
      </div>
    }
  `
})
export class RefundsComponent implements OnInit {
  private paymentApi = inject(PaymentService);
  private fb = inject(FormBuilder);
  private toast = inject(ToastService);

  loading = signal(true);
  deciding = signal(false);
  error = signal('');
  refunds = signal<RefundRecord[]>([]);
  statusFilter = signal<RefundStatus | ''>('');
  page = signal(0);
  totalElements = signal(0);
  pendingApprove = signal<RefundRecord | null>(null);
  pendingReject = signal<RefundRecord | null>(null);

  readonly fmtDate = formatDate;

  rejectForm = this.fb.nonNullable.group({
    reason: ['', [Validators.required, Validators.maxLength(500)]]
  });

  ngOnInit(): void {
    void this.load(0);
  }

  async load(pageIndex: number): Promise<void> {
    this.loading.set(true);
    this.error.set('');
    try {
      const res = await firstValueFrom(this.paymentApi.listRefundRequests({ status: this.statusFilter(), page: pageIndex, size: 20 }));
      this.refunds.set(res.content ?? []);
      this.page.set(res.page ?? pageIndex);
      this.totalElements.set(res.totalElements ?? 0);
    } catch (err) {
      this.error.set(extractErrorMessage(err, 'Could not load refund requests.'));
    } finally {
      this.loading.set(false);
    }
  }

  openReject(r: RefundRecord): void {
    this.rejectForm.reset({ reason: '' });
    this.pendingReject.set(r);
  }

  async confirmApprove(): Promise<void> {
    const r = this.pendingApprove();
    if (!r) return;
    this.deciding.set(true);
    try {
      await firstValueFrom(this.paymentApi.approveRefund(r.id));
      this.pendingApprove.set(null);
      this.toast.success(`Refund #${r.id} approved.`);
      await this.load(this.page());
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not approve refund.'));
    } finally {
      this.deciding.set(false);
    }
  }

  async confirmReject(): Promise<void> {
    const r = this.pendingReject();
    if (!r || this.rejectForm.invalid) return;
    this.deciding.set(true);
    try {
      await firstValueFrom(this.paymentApi.rejectRefund(r.id, this.rejectForm.getRawValue().reason));
      this.pendingReject.set(null);
      this.toast.success(`Refund #${r.id} rejected.`);
      await this.load(this.page());
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not reject refund.'));
    } finally {
      this.deciding.set(false);
    }
  }
}
