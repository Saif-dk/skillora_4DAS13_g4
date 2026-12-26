import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from './api.service';
import {
  Complaint,
  ComplaintCategory,
  ComplaintReply,
  ComplaintStats,
  ComplaintStatus,
  CreateComplaintRequest,
  UpdateComplaintRequest
} from '../models/models';

@Injectable({ providedIn: 'root' })
export class ComplaintService {
  private api = inject(ApiService);

  getCategories(): Observable<ComplaintCategory[]> {
    return this.api.get<ComplaintCategory[]>('/api/v1/complaint-categories');
  }

  createCategory(name: string): Observable<ComplaintCategory> {
    return this.api.post<ComplaintCategory>('/api/v1/complaint-categories', { name });
  }

  deleteCategory(id: string): Observable<void> {
    return this.api.delete<void>(`/api/v1/complaint-categories/${id}`);
  }

  listMine(status?: ComplaintStatus | ''): Observable<Complaint[]> {
    return this.api.get<Complaint[]>('/api/v1/complaints', { status: status || undefined });
  }

  listAdmin(params?: { status?: ComplaintStatus | ''; categoryId?: string; q?: string }): Observable<Complaint[]> {
    return this.api.get<Complaint[]>('/api/v1/admin/complaints', {
      status: params?.status || undefined,
      categoryId: params?.categoryId || undefined,
      q: params?.q || undefined
    });
  }

  getStats(): Observable<ComplaintStats> {
    return this.api.get<ComplaintStats>('/api/v1/admin/complaints/stats');
  }

  getById(id: string): Observable<Complaint> {
    return this.api.get<Complaint>(`/api/v1/complaints/${id}`);
  }

  create(body: CreateComplaintRequest): Observable<Complaint> {
    return this.api.post<Complaint>('/api/v1/complaints', body);
  }

  update(id: string, body: UpdateComplaintRequest): Observable<Complaint> {
    return this.api.put<Complaint>(`/api/v1/complaints/${id}`, body);
  }

  delete(id: string): Observable<void> {
    return this.api.delete<void>(`/api/v1/complaints/${id}`);
  }

  getReplies(id: string): Observable<ComplaintReply[]> {
    return this.api.get<ComplaintReply[]>(`/api/v1/complaints/${id}/replies`);
  }

  addReply(id: string, content: string): Observable<ComplaintReply> {
    return this.api.post<ComplaintReply>(`/api/v1/complaints/${id}/replies`, { content });
  }

  updateReply(complaintId: string, replyId: string, content: string): Observable<ComplaintReply> {
    return this.api.put<ComplaintReply>(`/api/v1/complaints/${complaintId}/replies/${replyId}`, { content });
  }

  deleteReply(complaintId: string, replyId: string): Observable<void> {
    return this.api.delete<void>(`/api/v1/complaints/${complaintId}/replies/${replyId}`);
  }

  assign(id: string): Observable<Complaint> {
    return this.api.patch<Complaint>(`/api/v1/admin/complaints/${id}/assign`);
  }

  updateStatus(id: string, status: 'IN_PROGRESS' | 'ACCEPTED' | 'REJECTED'): Observable<Complaint> {
    return this.api.patch<Complaint>(`/api/v1/admin/complaints/${id}/status`, { status });
  }
}
