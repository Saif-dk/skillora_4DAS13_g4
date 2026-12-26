import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from './api.service';
import {
  InitiatePaymentRequest,
  InvoiceRecord,
  PageResponse,
  PaymentRecord,
  PaymentStatus,
  PaymentStatusInfo,
  RefundRecord,
  RefundRequestPayload,
  RefundStatus
} from '../models/models';

@Injectable({ providedIn: 'root' })
export class PaymentService {
  private api = inject(ApiService);

  /**
   * Authenticated student initiates a payment request for a PENDING_PAYMENT enrollment.
   * Requires a client-generated Idempotency-Key header.
   */
  initiate(request: InitiatePaymentRequest, idempotencyKey: string): Observable<PaymentRecord> {
    return this.api.post<PaymentRecord>('/api/payments', request, {
      'Idempotency-Key': idempotencyKey
    });
  }

  /**
   * Authenticated user's own payments (uses JWT identity, paginated).
   */
  getMyPayments(page = 0, size = 20): Observable<PageResponse<PaymentRecord>> {
    return this.api.get<PageResponse<PaymentRecord>>('/api/payments/mine', {
      page,
      size,
      sort: 'createdAt,desc'
    });
  }

  /**
   * Admin search over all payments.
   */
  searchAdmin(params?: { status?: PaymentStatus | ''; studentId?: string; page?: number; size?: number }): Observable<PageResponse<PaymentRecord>> {
    return this.api.get<PageResponse<PaymentRecord>>('/api/payments', {
      status: params?.status || undefined,
      studentId: params?.studentId || undefined,
      page: params?.page ?? 0,
      size: params?.size ?? 20,
      sort: 'createdAt,desc'
    });
  }

  getById(id: number | string): Observable<PaymentRecord> {
    return this.api.get<PaymentRecord>(`/api/payments/${id}`);
  }

  getStatus(id: number | string): Observable<PaymentStatusInfo> {
    return this.api.get<PaymentStatusInfo>(`/api/payments/${id}/status`);
  }

  /**
   * Admin approves a PENDING payment (generates invoice + activates enrollment via outbox event).
   */
  approve(id: number): Observable<PaymentRecord> {
    return this.api.post<PaymentRecord>(`/api/payments/${id}/approve`, {});
  }

  /**
   * Admin rejects a PENDING payment with a mandatory reason.
   */
  reject(id: number, reason: string): Observable<PaymentRecord> {
    return this.api.post<PaymentRecord>(`/api/payments/${id}/reject`, { reason });
  }

  getInvoiceByPayment(paymentId: number): Observable<InvoiceRecord> {
    return this.api.get<InvoiceRecord>(`/api/payments/${paymentId}/invoice`);
  }

  getInvoice(invoiceId: number): Observable<InvoiceRecord> {
    return this.api.get<InvoiceRecord>(`/api/invoices/${invoiceId}`);
  }

  downloadInvoicePdf(invoiceId: number): Observable<Blob> {
    return this.api.getBlob(`/api/invoices/${invoiceId}/download`);
  }

  requestRefund(paymentId: number, payload: RefundRequestPayload): Observable<RefundRecord> {
    return this.api.post<RefundRecord>(`/api/payments/${paymentId}/refund-requests`, payload);
  }

  getPaymentRefunds(paymentId: number, page = 0, size = 20): Observable<PageResponse<RefundRecord>> {
    return this.api.get<PageResponse<RefundRecord>>(`/api/payments/${paymentId}/refunds`, { page, size });
  }

  listRefundRequests(params?: { status?: RefundStatus | ''; page?: number; size?: number }): Observable<PageResponse<RefundRecord>> {
    return this.api.get<PageResponse<RefundRecord>>('/api/refund-requests', {
      status: params?.status || undefined,
      page: params?.page ?? 0,
      size: params?.size ?? 20,
      sort: 'requestedAt,desc'
    });
  }

  approveRefund(refundId: number): Observable<RefundRecord> {
    return this.api.post<RefundRecord>(`/api/refund-requests/${refundId}/approve`, {});
  }

  rejectRefund(refundId: number, reason: string): Observable<RefundRecord> {
    return this.api.post<RefundRecord>(`/api/refund-requests/${refundId}/reject`, { reason });
  }
}
