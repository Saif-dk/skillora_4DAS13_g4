import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { PaymentService } from '../../core/services/payment.service';
import { ToastService } from '../../core/services/toast.service';
import { InvoiceRecord, PaymentRecord, RefundRecord } from '../../core/models/models';
import { extractErrorMessage, formatDate, formatMoney } from '../../core/utils/format';
import { StatusBadgeComponent } from '../../shared/components/status-badge.component';
import { LoadingStateComponent } from '../../shared/components/loading-state.component';
import { ConfirmModalComponent } from '../../shared/components/confirm-modal.component';

@Component({
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, StatusBadgeComponent, LoadingStateComponent, ConfirmModalComponent],
  template: `
    <a routerLink="/app/payments" class="back-link">← Back to payments</a>

    @if (loading()) {
      <app-loading-state label="Loading payment details…" />
    } @else if (error()) {
      <div class="alert alert-error"><span>{{ error() }}</span><button type="button" (click)="load()">Retry</button></div>
    } @else {
      @if (payment(); as p) {
      <section class="page-heading">
        <div>
          <div class="flex-row">
            <span class="eyebrow">Payment #{{ p.id }}</span>
            <app-status-badge [status]="p.status" />
          </div>
          <h1>{{ p.courseTitle || ('Course #' + p.courseId) }}</h1>
          <p>Enrollment #{{ p.enrollmentId }} · Created {{ fmtDate(p.createdAt) }}</p>
        </div>
        <div class="heading-actions">
          @if (invoice()) {
            <button type="button" class="btn btn-outline" (click)="downloadPdf()">Download Invoice PDF</button>
          }
          @if (isAdmin() && p.status === 'PENDING') {
            <button type="button" class="btn btn-success" (click)="approveOpen.set(true)">Approve Payment</button>
            <button type="button" class="btn btn-danger" (click)="rejectOpen.set(true)">Reject Payment</button>
          }
        </div>
      </section>

      <!-- Visual 3-Step Workflow Timeline -->
      <div class="steps-timeline">
        <div class="step-item done">
          <div class="step-num">Step 1 · Done</div>
          <div class="step-title">Enrollment Created</div>
          <div class="step-desc">Enrollment #{{ p.enrollmentId }} linked to your account.</div>
        </div>
        <div class="step-item done">
          <div class="step-num">Step 2 · Done</div>
          <div class="step-title">Payment Requested</div>
          <div class="step-desc">{{ fmtMoney(p.amount, p.currency) }} via {{ p.paymentMethod === 'BANK_TRANSFER' ? 'Bank Transfer' : 'Card' }}.</div>
        </div>
        <div class="step-item" [class]="step3Class(p.status)">
          <div class="step-num">Step 3 · {{ step3Label(p.status) }}</div>
          <div class="step-title">{{ step3Title(p.status) }}</div>
          <div class="step-desc">{{ step3Desc(p) }}</div>
        </div>
      </div>

      @if (p.failureReason) {
        <div class="alert alert-error">
          <span><b>Rejection / failure reason:</b> {{ p.failureReason }}</span>
        </div>
      }

      <div class="detail-grid">
        <section class="panel">
          <div class="panel-head"><div><div class="eyebrow">Transaction</div><h3>Payment Details</h3></div></div>
          <div class="summary-box">
            <div class="summary-item"><small>Payment ID</small><b>#{{ p.id }}</b></div>
            <div class="summary-item"><small>Status</small><app-status-badge [status]="p.status" /></div>
            <div class="summary-item"><small>Amount</small><b>{{ fmtMoney(p.amount, p.currency) }}</b></div>
            <div class="summary-item"><small>Refunded</small><b>{{ fmtMoney(p.refundedAmount ?? 0, p.currency) }}</b></div>
            <div class="summary-item"><small>Method</small><b>{{ p.paymentMethod === 'BANK_TRANSFER' ? 'Bank Transfer' : 'Card' }}</b></div>
            <div class="summary-item"><small>Payment Date</small><b>{{ fmtDate(p.paymentDate) }}</b></div>
            <div class="summary-item"><small>Course ID</small><b>{{ p.courseId }}</b></div>
            <div class="summary-item"><small>Enrollment ID</small><b>{{ p.enrollmentId }}</b></div>
            @if (isAdmin()) {
              <div class="summary-item" style="grid-column: 1 / -1;"><small>Student ID</small><b class="mono">{{ p.studentId }}</b></div>
            }
          </div>

          @if (canRequestRefund()) {
            <div style="border-top: 1px solid var(--line); padding-top: 20px; margin-top: 10px;">
              <h3 style="font-size: 18px; margin-bottom: 12px;">Request a Refund</h3>
              <form [formGroup]="refundForm" (ngSubmit)="submitRefund()">
                <div class="form-grid">
                  <div class="form-field">
                    <label for="refundAmount">Amount (optional — leave blank for full remaining)</label>
                    <input id="refundAmount" type="number" step="0.01" min="0.01" [max]="remainingRefundable()" formControlName="amount" [placeholder]="remainingRefundable().toFixed(2)" />
                  </div>
                  <div class="form-field full">
                    <label for="refundReason">Reason *</label>
                    <textarea id="refundReason" rows="2" formControlName="reason" placeholder="Why are you requesting a refund?"></textarea>
                  </div>
                </div>
                <div class="form-actions">
                  <button type="submit" class="btn btn-outline" [disabled]="submittingRefund() || refundForm.invalid">
                    {{ submittingRefund() ? 'Submitting…' : 'Submit Refund Request' }}
                  </button>
                </div>
              </form>
            </div>
          }
        </section>

        <div style="display: flex; flex-direction: column; gap: 20px;">
          <section class="panel">
            <div class="panel-head"><div><div class="eyebrow">Receipt</div><h3>Invoice</h3></div></div>
            @if (invoice(); as inv) {
              <div class="summary-box" style="grid-template-columns: 1fr;">
                <div class="summary-item"><small>Invoice Number</small><b>{{ inv.invoiceNumber }}</b></div>
                <div class="summary-item"><small>Status</small><app-status-badge [status]="inv.status" /></div>
                <div class="summary-item"><small>Amount</small><b>{{ fmtMoney(inv.amount, inv.currency) }}</b></div>
                <div class="summary-item"><small>Issued On</small><b>{{ fmtDate(inv.issueDate) }}</b></div>
              </div>
              <button type="button" class="btn btn-primary" style="width: 100%;" (click)="downloadPdf()">
                Download PDF Invoice
              </button>
            } @else {
              <p class="muted text-sm">An invoice is generated automatically once the payment is approved by an administrator.</p>
            }
          </section>

          <section class="panel">
            <div class="panel-head"><div><div class="eyebrow">History</div><h3>Refunds ({{ refunds().length }})</h3></div></div>
            <div class="mini-list">
              @for (r of refunds(); track r.id) {
                <div class="mini-row" style="align-items: flex-start;">
                  <div>
                    <b>#{{ r.id }} · {{ fmtMoney(r.amount, p.currency) }}</b>
                    <small>{{ r.reason }}</small>
                    @if (r.decisionReason) {
                      <small style="color: var(--rose-ink);">Decision note: {{ r.decisionReason }}</small>
                    }
                  </div>
                  <app-status-badge [status]="r.status" />
                </div>
              } @empty {
                <p class="muted text-sm">No refund requests on this payment.</p>
              }
            </div>
          </section>
        </div>
      </div>
    }
    }

    <app-confirm-modal
      [open]="approveOpen()"
      title="Approve payment?"
      message="Approving this payment will generate the invoice PDF and emit the activation event for the student's enrollment."
      confirmLabel="Approve"
      [busy]="deciding()"
      (confirmed)="confirmApprove()"
      (cancelled)="approveOpen.set(false)"
    />

    @if (rejectOpen()) {
      <div class="modal-backdrop" (click)="rejectOpen.set(false)">
        <div class="modal-card" (click)="$event.stopPropagation()">
          <div class="modal-header">
            <h2>Reject payment</h2>
            <button type="button" class="modal-close" (click)="rejectOpen.set(false)">&times;</button>
          </div>
          <form [formGroup]="rejectForm" (ngSubmit)="confirmReject()">
            <div class="form-field">
              <label>Rejection reason *</label>
              <textarea rows="3" formControlName="reason"></textarea>
            </div>
            <div class="form-actions">
              <button type="button" class="btn btn-outline" (click)="rejectOpen.set(false)">Cancel</button>
              <button type="submit" class="btn btn-danger-solid" [disabled]="deciding() || rejectForm.invalid">Reject</button>
            </div>
          </form>
        </div>
      </div>
    }
  `
})
export class PaymentDetailComponent implements OnInit {
  private route = inject(ActivatedRoute);
  auth = inject(AuthService);
  private paymentApi = inject(PaymentService);
  private fb = inject(FormBuilder);
  private toast = inject(ToastService);

  loading = signal(true);
  error = signal('');
  payment = signal<PaymentRecord | null>(null);
  invoice = signal<InvoiceRecord | null>(null);
  refunds = signal<RefundRecord[]>([]);
  submittingRefund = signal(false);
  deciding = signal(false);
  approveOpen = signal(false);
  rejectOpen = signal(false);

  readonly fmtDate = formatDate;
  readonly fmtMoney = formatMoney;
  isAdmin = computed(() => this.auth.role() === 'ADMIN');

  remainingRefundable = computed(() => {
    const p = this.payment();
    if (!p) return 0;
    return Math.max(0, Number(p.amount) - Number(p.refundedAmount ?? 0));
  });

  canRequestRefund = computed(() => {
    const p = this.payment();
    return (
      this.auth.role() === 'STUDENT' &&
      !!p &&
      (p.status === 'SUCCESS' || p.status === 'PARTIALLY_REFUNDED') &&
      this.remainingRefundable() > 0
    );
  });

  refundForm = this.fb.group({
    amount: [null as number | null],
    reason: ['', [Validators.required, Validators.maxLength(500)]]
  });

  rejectForm = this.fb.nonNullable.group({
    reason: ['', [Validators.required, Validators.maxLength(500)]]
  });

  private paymentId = 0;

  ngOnInit(): void {
    this.route.paramMap.subscribe(params => {
      this.paymentId = Number(params.get('id'));
      void this.load();
    });
  }

  async load(): Promise<void> {
    this.loading.set(true);
    this.error.set('');
    try {
      const p = await firstValueFrom(this.paymentApi.getById(this.paymentId));
      this.payment.set(p);

      const [invR, refR] = await Promise.allSettled([
        p.invoiceId ? firstValueFrom(this.paymentApi.getInvoiceByPayment(p.id)) : Promise.resolve(null),
        firstValueFrom(this.paymentApi.getPaymentRefunds(p.id))
      ]);
      if (invR.status === 'fulfilled') this.invoice.set(invR.value);
      if (refR.status === 'fulfilled') this.refunds.set(refR.value.content ?? []);
    } catch (err) {
      this.error.set(extractErrorMessage(err, 'Could not load payment details.'));
    } finally {
      this.loading.set(false);
    }
  }

  step3Class(status: string): string {
    if (status === 'SUCCESS' || status === 'PARTIALLY_REFUNDED' || status === 'REFUNDED') return 'done';
    if (status === 'FAILED') return 'failed';
    return 'current';
  }

  step3Label(status: string): string {
    if (status === 'PENDING') return 'Waiting';
    if (status === 'FAILED') return 'Rejected';
    return 'Complete';
  }

  step3Title(status: string): string {
    if (status === 'PENDING') return 'Admin Verification';
    if (status === 'FAILED') return 'Payment Rejected';
    if (status === 'REFUNDED') return 'Refunded';
    return 'Approved & Active';
  }

  step3Desc(p: PaymentRecord): string {
    if (p.status === 'PENDING') return 'An administrator will review and approve or reject this request.';
    if (p.status === 'FAILED') return p.failureReason || 'This payment request was not approved.';
    if (p.status === 'REFUNDED') return 'Full amount has been refunded.';
    return 'Invoice issued and enrollment activation triggered.';
  }

  async downloadPdf(): Promise<void> {
    const inv = this.invoice();
    if (!inv) return;
    try {
      const blob = await firstValueFrom(this.paymentApi.downloadInvoicePdf(inv.id));
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `${inv.invoiceNumber || 'invoice-' + inv.id}.pdf`;
      a.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not download invoice.'));
    }
  }

  async submitRefund(): Promise<void> {
    if (this.refundForm.invalid) return;
    this.submittingRefund.set(true);
    try {
      const raw = this.refundForm.getRawValue();
      await firstValueFrom(
        this.paymentApi.requestRefund(this.paymentId, {
          amount: raw.amount && raw.amount > 0 ? Number(raw.amount) : undefined,
          reason: (raw.reason ?? '').trim()
        })
      );
      this.refundForm.reset();
      this.toast.success('Refund request submitted.');
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not request refund.'));
    } finally {
      this.submittingRefund.set(false);
    }
  }

  async confirmApprove(): Promise<void> {
    this.deciding.set(true);
    try {
      await firstValueFrom(this.paymentApi.approve(this.paymentId));
      this.approveOpen.set(false);
      this.toast.success('Payment approved.');
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not approve payment.'));
    } finally {
      this.deciding.set(false);
    }
  }

  async confirmReject(): Promise<void> {
    if (this.rejectForm.invalid) return;
    this.deciding.set(true);
    try {
      await firstValueFrom(this.paymentApi.reject(this.paymentId, this.rejectForm.getRawValue().reason));
      this.rejectOpen.set(false);
      this.toast.success('Payment rejected.');
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not reject payment.'));
    } finally {
      this.deciding.set(false);
    }
  }
}
