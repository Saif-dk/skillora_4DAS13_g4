import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from './api.service';
import {
  AdminUpdateUserRequest,
  ChangePasswordRequest,
  UpdateProfileRequest,
  UserProfile
} from '../models/models';

@Injectable({ providedIn: 'root' })
export class UserService {
  private api = inject(ApiService);

  getMe(): Observable<UserProfile> {
    return this.api.get<UserProfile>('/api/v1/users/me');
  }

  updateMe(body: UpdateProfileRequest): Observable<UserProfile> {
    return this.api.put<UserProfile>('/api/v1/users/me', body);
  }

  changePassword(body: ChangePasswordRequest): Observable<{ message: string }> {
    return this.api.put<{ message: string }>('/api/v1/users/me/password', body);
  }

  deleteMe(): Observable<unknown> {
    return this.api.delete('/api/v1/users/me');
  }

  listAdmin(params?: { role?: string; status?: string; q?: string }): Observable<UserProfile[]> {
    return this.api.get<UserProfile[]>('/api/v1/admin/users', {
      role: params?.role || undefined,
      status: params?.status || undefined,
      q: params?.q || undefined
    });
  }

  getAdminUser(id: string): Observable<UserProfile> {
    return this.api.get<UserProfile>(`/api/v1/admin/users/${id}`);
  }

  updateAdminUser(id: string, body: AdminUpdateUserRequest): Observable<UserProfile> {
    return this.api.put<UserProfile>(`/api/v1/admin/users/${id}`, body);
  }

  activateUser(id: string): Observable<UserProfile> {
    return this.api.patch<UserProfile>(`/api/v1/admin/users/${id}/activate`);
  }

  deactivateUser(id: string): Observable<UserProfile> {
    return this.api.patch<UserProfile>(`/api/v1/admin/users/${id}/deactivate`);
  }

  deleteAdminUser(id: string): Observable<unknown> {
    return this.api.delete(`/api/v1/admin/users/${id}`);
  }
}
