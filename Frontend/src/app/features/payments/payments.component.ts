import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { PaymentService } from '../../core/services/payment.service';
import { ClassService } from '../../core/services/class.service';
import { CourseService } from '../../core/services/course.service';
import { ToastService } from '../../core/services/toast.service';
import {
  Classroom,
  CourseDetail,
  Enrollment,
  PaymentMethod,
  PaymentRecord,
  PaymentStatus
} from '../../core/models/models';
import { extractErrorMessage, formatDate, formatMoney, generateIdempotencyKey } from '../../core/utils/format';
import { StatusBadgeComponent } from '../../shared/components/status-badge.component';
import { LoadingStateComponent } from '../../shared/components/loading-state.component';
import { EmptyStateComponent } from '../../shared/components/empty-state.component';
import { ConfirmModalComponent } from '../../shared/components/confirm-modal.component';

interface PayableEnrollment {
  enrollment: Enrollment;
  classroom: Classroom;
  course: CourseDetail;
  existingLivePayment?: PaymentRecord;
}

@Component({
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, StatusBadgeComponent, LoadingStateComponent, EmptyStateComponent, ConfirmModalComponent],
  template: `
    <section class="page-heading">
      <div>
        <div class="eyebrow">{{ isAdmin() ? 'Payment Operations' : 'Billing & Receipts' }}</div>
        <h1>{{ isAdmin() ? 'Payments Management' : 'My Payments' }}</h1>
        <p>
          {{
            isAdmin()
              ? 'Review student payment requests, approve or reject pending requests, and download invoices.'
              : 'View your payment history, submit payment requests for pending enrollments, and download invoices.'
          }}
        </p>
      </div>
      <div class="heading-actions">
        <button type="button" class="btn btn-outline" (click)="load(page())">Refresh</button>
      </div>
    </section>

    <div class="info-banner">
      <div>
        <b>How Skillora payments work</b>
        <p>
          Skillora uses a verified approval workflow (no external card redirect or checkout URL is configured in the backend).
          Students submit a <strong>Card</strong> or <strong>Bank Transfer</strong> payment request linked to their enrollment.
          Once an administrator approves the request, an invoice PDF is issued and the enrollment is automatically activated.
        </p>
      </div>
    </div>

    <!-- STUDENT: enrollments awaiting payment initiation -->
    @if (!isAdmin() && payableEnrollments().length) {
      <section class="panel mb-3" style="border-color: var(--purple-border); background: #fbfaff;">
        <div class="panel-head">
          <div>
            <div class="eyebrow">Action required</div>
            <h3>Enrollments Awaiting Payment</h3>
            <p>Submit a payment request for any enrollment below to begin verification.</p>
          </div>
          <span class="count-chip">{{ unsubmittedPayableCount() }} to submit</span>
        </div>

        <div class="table-wrap">
          <table class="clean-table">
            <thead>
              <tr>
                <th>Class & Enrollment</th>
                <th>Course</th>
                <th>Amount Due</th>
                <th>Payment Status</th>
                <th>Action</th>
              </tr>
            </thead>
            <tbody>
              @for (item of payableEnrollments(); track item.enrollment.id) {
                <tr>
                  <td>
                    <span class="cell-primary">{{ item.classroom.name }}</span>
                    <span class="cell-sub">Enrollment #{{ item.enrollment.id }} · <app-status-badge [status]="item.enrollment.status" /></span>
                  </td>
                  <td>{{ item.course.title }}</td>
                  <td><b style="font-size: 15.5px;">{{ fmtMoney(item.course.price, item.course.currency || 'EUR') }}</b></td>
                  <td>
                    @if (item.existingLivePayment; as live) {
                      <app-status-badge [status]="live.status" />
                    } @else {
                      <span class="status-badge badge-neutral">Not submitted</span>
                    }
                  </td>
                  <td>
                    @if (item.existingLivePayment; as live) {
                      <a [routerLink]="['/app/payments', live.id]" class="btn btn-outline btn-sm">View Payment #{{ live.id }} →</a>
                    } @else {
                      <button type="button" class="btn btn-primary btn-sm" (click)="openPayModal(item)">
                        Submit Payment Request
                      </button>
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      </section>
    }

    <!-- Filter bar -->
    @if (isAdmin()) {
      <div class="toolbar">
        <select [value]="statusFilter()" (change)="statusFilter.set($any($event.target).value); load(0)">
          <option value="">All statuses</option>
          <option value="PENDING">Pending</option>
          <option value="SUCCESS">Success</option>
          <option value="FAILED">Failed / Rejected</option>
          <option value="PARTIALLY_REFUNDED">Partially Refunded</option>
          <option value="REFUNDED">Refunded</option>
        </select>
        <div class="search-box">
          <span>⌕</span>
          <input
            type="text"
            [value]="studentFilter()"
            (input)="studentFilter.set($any($event.target).value)"
            (keyup.enter)="load(0)"
            placeholder="Filter by student ID…"
          />
        </div>
        <button type="button" class="btn btn-outline" (click)="load(0)">Apply Filter</button>
      </div>
    } @else {
      <div class="tabs">
        <button type="button" class="tab-btn" [class.active]="studentTab() === 'ALL'" (click)="studentTab.set('ALL')">All ({{ payments().length }})</button>
        <button type="button" class="tab-btn" [class.active]="studentTab() === 'PENDING'" (click)="studentTab.set('PENDING')">Pending</button>
        <button type="button" class="tab-btn" [class.active]="studentTab() === 'SUCCESS'" (click)="studentTab.set('SUCCESS')">Completed</button>
        <button type="button" class="tab-btn" [class.active]="studentTab() === 'FAILED'" (click)="studentTab.set('FAILED')">Failed / Rejected</button>
        <button type="button" class="tab-btn" [class.active]="studentTab() === 'REFUNDED'" (click)="studentTab.set('REFUNDED')">Refunded</button>
      </div>
    }

    @if (error()) {
      <div class="alert alert-error">
        <span>{{ error() }}</span>
        <button type="button" (click)="load(page())">Retry</button>
      </div>
    }

    @if (loading()) {
      <app-loading-state label="Loading payments…" />
    } @else {
      <div class="panel">
        <div class="panel-head">
          <div>
            <div class="eyebrow">Ledger</div>
            <h3>{{ isAdmin() ? 'All Payment Requests' : 'Your Payment History' }}</h3>
          </div>
          <span class="count-chip">{{ totalElements() }} record(s)</span>
        </div>

        @if (displayedPayments().length) {
          <div class="table-wrap">
            <table class="clean-table">
              <thead>
                <tr>
                  <th>Payment</th>
                  <th>Course</th>
                  @if (isAdmin()) { <th>Student ID</th> }
                  <th>Amount</th>
                  <th>Method</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                @for (p of displayedPayments(); track p.id) {
                  <tr>
                    <td>
                      <span class="cell-primary">#{{ p.id }}</span>
                      <span class="cell-sub">{{ fmtDate(p.createdAt) }}</span>
                    </td>
                    <td>
                      <span class="cell-primary">{{ p.courseTitle || ('Course #' + p.courseId) }}</span>
                      <span class="cell-sub">Enrollment #{{ p.enrollmentId }}</span>
                    </td>
                    @if (isAdmin()) {
                      <td><span class="mono">{{ p.studentId }}</span></td>
                    }
                    <td>
                      <b style="font-size: 15px;">{{ fmtMoney(p.amount, p.currency) }}</b>
                      @if (p.refundedAmount && p.refundedAmount > 0) {
                        <span class="cell-sub">Refunded: {{ fmtMoney(p.refundedAmount, p.currency) }}</span>
                      }
                    </td>
                    <td>{{ p.paymentMethod === 'BANK_TRANSFER' ? 'Bank Transfer' : 'Card' }}</td>
                    <td>
                      <app-status-badge [status]="p.status" />
                      @if (p.failureReason) {
                        <span class="cell-sub" style="color: var(--rose-ink);">{{ p.failureReason }}</span>
                      }
                    </td>
                    <td>
                      <div class="table-actions">
                        <a [routerLink]="['/app/payments', p.id]" class="action-link">Details</a>
                        @if (p.invoiceId) {
                          <button type="button" class="action-link" (click)="downloadInvoice(p.invoiceId!)">Invoice PDF</button>
                        }
                        @if (isAdmin() && p.status === 'PENDING') {
                          <button type="button" class="btn btn-success btn-sm" (click)="pendingApprove.set(p)">Approve</button>
                          <button type="button" class="btn btn-danger btn-sm" (click)="openRejectModal(p)">Reject</button>
                        }
                      </div>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>

          @if (totalPages() > 1) {
            <div class="pagination">
              <span>Page {{ page() + 1 }} of {{ totalPages() }} ({{ totalElements() }} total)</span>
              <div class="pagination-controls">
                <button type="button" class="btn btn-outline btn-sm" [disabled]="page() === 0" (click)="load(page() - 1)">Previous</button>
                <button type="button" class="btn btn-outline btn-sm" [disabled]="page() + 1 >= totalPages()" (click)="load(page() + 1)">Next</button>
              </div>
            </div>
          }
        } @else {
          <app-empty-state
            icon="💳"
            title="No payments to show"
            [message]="isAdmin() ? 'No payment requests match the current filters.' : 'When you enroll in a class and submit a payment request, it will appear here.'"
          >
            @if (!isAdmin()) {
              <a routerLink="/app/classes" class="btn btn-primary">Browse Classes</a>
            }
          </app-empty-state>
        }
      </div>
    }

    <!-- STUDENT: Submit payment modal -->
    @if (activePayItem(); as item) {
      <div class="modal-backdrop" (click)="activePayItem.set(null)">
        <div class="modal-card" (click)="$event.stopPropagation()">
          <div class="modal-header">
            <div>
              <span class="eyebrow">Submit payment request</span>
              <h2 style="margin-top: 6px;">{{ item.course.title }}</h2>
            </div>
            <button type="button" class="modal-close" (click)="activePayItem.set(null)">&times;</button>
          </div>

          <div class="summary-box">
            <div class="summary-item"><small>Class</small><b>{{ item.classroom.name }}</b></div>
            <div class="summary-item"><small>Enrollment ID</small><b>#{{ item.enrollment.id }}</b></div>
            <div class="summary-item"><small>Course Price</small><b>{{ fmtMoney(item.course.price, item.course.currency || 'EUR') }}</b></div>
            <div class="summary-item"><small>Currency</small><b>{{ (item.course.currency || 'EUR').toUpperCase() }}</b></div>
          </div>

          <form [formGroup]="payForm" (ngSubmit)="submitPayment()">
            <div class="form-field mb-2">
              <label for="paymentMethod">Payment method *</label>
              <select id="paymentMethod" formControlName="paymentMethod">
                <option value="CARD">Card (manual verification)</option>
                <option value="BANK_TRANSFER">Bank Transfer</option>
              </select>
            </div>
            <p class="field-hint">
              The amount and currency are locked to the published course price verified by the backend.
              No card details are collected here because no online payment gateway is integrated yet.
            </p>
            <div class="form-actions">
              <button type="button" class="btn btn-outline" (click)="activePayItem.set(null)" [disabled]="submitting()">Cancel</button>
              <button type="submit" class="btn btn-primary" [disabled]="submitting() || !item.course.price || item.course.price <= 0">
                {{ submitting() ? 'Submitting…' : 'Confirm & Submit Request' }}
              </button>
            </div>
          </form>
        </div>
      </div>
    }

    <!-- ADMIN: Reject payment modal -->
    @if (pendingReject(); as rej) {
      <div class="modal-backdrop" (click)="pendingReject.set(null)">
        <div class="modal-card" (click)="$event.stopPropagation()">
          <div class="modal-header">
            <h2>Reject payment #{{ rej.id }}</h2>
            <button type="button" class="modal-close" (click)="pendingReject.set(null)">&times;</button>
          </div>
          <form [formGroup]="rejectForm" (ngSubmit)="confirmReject()">
            <div class="form-field">
              <label for="reason">Rejection reason *</label>
              <textarea id="reason" rows="3" formControlName="reason" placeholder="Explain why this payment request is rejected…"></textarea>
              @if (rejectForm.controls.reason.touched && rejectForm.controls.reason.invalid) {
                <span class="field-error">A reason is required (max 500 characters).</span>
              }
            </div>
            <div class="form-actions">
              <button type="button" class="btn btn-outline" (click)="pendingReject.set(null)">Cancel</button>
              <button type="submit" class="btn btn-danger-solid" [disabled]="deciding() || rejectForm.invalid">
                {{ deciding() ? 'Rejecting…' : 'Reject Payment' }}
              </button>
            </div>
          </form>
        </div>
      </div>
    }

    <app-confirm-modal
      [open]="!!pendingApprove()"
      title="Approve payment request?"
      [message]="'Approve payment #' + (pendingApprove()?.id || '') + ' for ' + fmtMoney(pendingApprove()?.amount, pendingApprove()?.currency) + '? This will issue an invoice PDF and activate the student enrollment.'"
      confirmLabel="Approve Payment"
      [busy]="deciding()"
      (confirmed)="confirmApprove()"
      (cancelled)="pendingApprove.set(null)"
    />
  `
})
export class PaymentsComponent implements OnInit {
  private route = inject(ActivatedRoute);
  auth = inject(AuthService);
  private paymentApi = inject(PaymentService);
  private classApi = inject(ClassService);
  private courseApi = inject(CourseService);
  private fb = inject(FormBuilder);
  private toast = inject(ToastService);

  loading = signal(true);
  submitting = signal(false);
  deciding = signal(false);
  error = signal('');
  payments = signal<PaymentRecord[]>([]);
  payableEnrollments = signal<PayableEnrollment[]>([]);
  page = signal(0);
  totalPages = signal(0);
  totalElements = signal(0);

  statusFilter = signal<PaymentStatus | ''>('');
  studentFilter = signal('');
  studentTab = signal<'ALL' | 'PENDING' | 'SUCCESS' | 'FAILED' | 'REFUNDED'>('ALL');

  activePayItem = signal<PayableEnrollment | null>(null);
  pendingApprove = signal<PaymentRecord | null>(null);
  pendingReject = signal<PaymentRecord | null>(null);

  private idempotencyKeys = new Map<number, string>();
  private requestedEnrollmentId: number | null = null;

  readonly fmtDate = formatDate;
  readonly fmtMoney = formatMoney;
  isAdmin = computed(() => this.auth.role() === 'ADMIN');

  unsubmittedPayableCount = computed(
    () => this.payableEnrollments().filter(p => !p.existingLivePayment).length
  );

  displayedPayments = computed(() => {
    const list = this.payments();
    if (this.isAdmin() || this.studentTab() === 'ALL') return list;
    const tab = this.studentTab();
    if (tab === 'REFUNDED') {
      return list.filter(p => p.status === 'REFUNDED' || p.status === 'PARTIALLY_REFUNDED');
    }
    return list.filter(p => p.status === tab);
  });

  payForm = this.fb.nonNullable.group({
    paymentMethod: ['CARD' as PaymentMethod, Validators.required]
  });

  rejectForm = this.fb.nonNullable.group({
    reason: ['', [Validators.required, Validators.maxLength(500)]]
  });

  ngOnInit(): void {
    const enrParam = this.route.snapshot.queryParamMap.get('enrollmentId');
    this.requestedEnrollmentId = enrParam ? Number(enrParam) : null;
    void this.load(0);
  }

  async load(pageIndex: number): Promise<void> {
    this.loading.set(true);
    this.error.set('');
    try {
      if (this.isAdmin()) {
        const res = await firstValueFrom(
          this.paymentApi.searchAdmin({
            status: this.statusFilter(),
            studentId: this.studentFilter().trim(),
            page: pageIndex,
            size: 20
          })
        );
        this.payments.set(res.content ?? []);
        this.page.set(res.page ?? pageIndex);
        this.totalPages.set(res.totalPages ?? 0);
        this.totalElements.set(res.totalElements ?? 0);
      } else {
        // Strictly use GET /api/payments/mine (authenticated JWT identity).
        const res = await firstValueFrom(this.paymentApi.getMyPayments(pageIndex, 20));
        const mine = res.content ?? [];
        this.payments.set(mine);
        this.page.set(res.page ?? pageIndex);
        this.totalPages.set(res.totalPages ?? 0);
        this.totalElements.set(res.totalElements ?? 0);

        await this.loadPendingEnrollments(mine);
      }
    } catch (err) {
      this.error.set(extractErrorMessage(err, 'Could not load payments.'));
    } finally {
      this.loading.set(false);
    }
  }

  private async loadPendingEnrollments(myPayments: PaymentRecord[]): Promise<void> {
    const userId = this.auth.user()?.id;
    if (!userId) return;
    try {
      const [enrollments, classes] = await Promise.all([
        firstValueFrom(this.classApi.getStudentEnrollments(userId)),
        firstValueFrom(this.classApi.list())
      ]);
      const pending = (enrollments ?? []).filter(e => e.status === 'PENDING_PAYMENT');
      const items: PayableEnrollment[] = [];

      for (const enrollment of pending) {
        const classroom = (classes ?? []).find(c => c.id === enrollment.classroomId);
        if (!classroom) continue;
        try {
          const course = await firstValueFrom(this.courseApi.getById(classroom.courseId));
          const existingLivePayment = myPayments.find(
            p =>
              String(p.courseId) === String(classroom.courseId) &&
              (p.status === 'PENDING' || p.status === 'SUCCESS' || p.status === 'PARTIALLY_REFUNDED')
          );
          items.push({ enrollment, classroom, course, existingLivePayment });
        } catch {
          // Skip enrollment if course details cannot be loaded.
        }
      }
      this.payableEnrollments.set(items);

      if (this.requestedEnrollmentId) {
        const match = items.find(i => i.enrollment.id === this.requestedEnrollmentId && !i.existingLivePayment);
        this.requestedEnrollmentId = null;
        if (match) {
          this.openPayModal(match);
        }
      }
    } catch {
      this.payableEnrollments.set([]);
    }
  }

  openPayModal(item: PayableEnrollment): void {
    if (!this.idempotencyKeys.has(item.enrollment.id)) {
      this.idempotencyKeys.set(item.enrollment.id, generateIdempotencyKey(`enr-${item.enrollment.id}`));
    }
    this.payForm.reset({ paymentMethod: 'CARD' });
    this.activePayItem.set(item);
  }

  async submitPayment(): Promise<void> {
    const item = this.activePayItem();
    if (!item || !item.course.price || item.course.price <= 0) {
      this.toast.error('This course does not have a valid payable price configured.');
      return;
    }

    this.submitting.set(true);
    try {
      const idempotencyKey =
        this.idempotencyKeys.get(item.enrollment.id) ??
        generateIdempotencyKey(`enr-${item.enrollment.id}`);
      this.idempotencyKeys.set(item.enrollment.id, idempotencyKey);

      const created = await firstValueFrom(
        this.paymentApi.initiate(
          {
            courseId: String(item.course.id),
            enrollmentId: String(item.enrollment.id),
            amount: Number(item.course.price),
            currency: (item.course.currency || 'EUR').toUpperCase(),
            paymentMethod: this.payForm.getRawValue().paymentMethod
          },
          idempotencyKey
        )
      );
      this.idempotencyKeys.delete(item.enrollment.id);
      this.activePayItem.set(null);
      this.toast.success(`Payment request #${created.id} submitted (${created.status}). Awaiting admin approval.`);
      await this.load(0);
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not submit payment request.'));
    } finally {
      this.submitting.set(false);
    }
  }

  openRejectModal(p: PaymentRecord): void {
    this.rejectForm.reset({ reason: '' });
    this.pendingReject.set(p);
  }

  async confirmApprove(): Promise<void> {
    const p = this.pendingApprove();
    if (!p) return;
    this.deciding.set(true);
    try {
      await firstValueFrom(this.paymentApi.approve(p.id));
      this.pendingApprove.set(null);
      this.toast.success(`Payment #${p.id} approved. Invoice generated and enrollment activation queued.`);
      await this.load(this.page());
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not approve payment.'));
    } finally {
      this.deciding.set(false);
    }
  }

  async confirmReject(): Promise<void> {
    const p = this.pendingReject();
    if (!p || this.rejectForm.invalid) return;
    this.deciding.set(true);
    try {
      await firstValueFrom(this.paymentApi.reject(p.id, this.rejectForm.getRawValue().reason));
      this.pendingReject.set(null);
      this.toast.success(`Payment #${p.id} rejected.`);
      await this.load(this.page());
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not reject payment.'));
    } finally {
      this.deciding.set(false);
    }
  }

  async downloadInvoice(invoiceId: number): Promise<void> {
    try {
      const blob = await firstValueFrom(this.paymentApi.downloadInvoicePdf(invoiceId));
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `invoice-${invoiceId}.pdf`;
      a.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not download invoice PDF.'));
    }
  }
}
