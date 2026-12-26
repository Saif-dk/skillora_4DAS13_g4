import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from './api.service';
import {
  Classroom,
  ClassroomRequest,
  ClassSession,
  Enrollment,
  SessionRequest,
  SessionStatus
} from '../models/models';

@Injectable({ providedIn: 'root' })
export class ClassService {
  private api = inject(ApiService);

  list(params?: { courseId?: string; instructorId?: string }): Observable<Classroom[]> {
    return this.api.get<Classroom[]>('/api/v1/classes', {
      courseId: params?.courseId,
      instructorId: params?.instructorId
    });
  }

  getById(id: number | string): Observable<Classroom> {
    return this.api.get<Classroom>(`/api/v1/classes/${id}`);
  }

  create(body: ClassroomRequest): Observable<Classroom> {
    return this.api.post<Classroom>('/api/v1/classes', body);
  }

  update(id: number, body: ClassroomRequest): Observable<Classroom> {
    return this.api.put<Classroom>(`/api/v1/classes/${id}`, body);
  }

  delete(id: number): Observable<void> {
    return this.api.delete<void>(`/api/v1/classes/${id}`);
  }

  /**
   * Student self-enrollment using the authenticated JWT identity.
   * Never pass studentId from the frontend.
   */
  enroll(classId: number): Observable<Enrollment> {
    return this.api.post<Enrollment>(`/api/v1/classes/${classId}/enrollments`, {});
  }

  getClassEnrollments(classId: number): Observable<Enrollment[]> {
    return this.api.get<Enrollment[]>(`/api/v1/classes/${classId}/enrollments`);
  }

  getStudentEnrollments(studentId: string): Observable<Enrollment[]> {
    return this.api.get<Enrollment[]>('/api/v1/enrollments', { studentId });
  }

  cancelEnrollment(enrollmentId: number): Observable<void> {
    return this.api.delete<void>(`/api/v1/enrollments/${enrollmentId}`);
  }

  listSessions(classId: number): Observable<ClassSession[]> {
    return this.api.get<ClassSession[]>(`/api/v1/classes/${classId}/sessions`);
  }

  createSession(classId: number, body: SessionRequest): Observable<ClassSession> {
    return this.api.post<ClassSession>(`/api/v1/classes/${classId}/sessions`, body);
  }

  updateSession(sessionId: number, body: SessionRequest): Observable<ClassSession> {
    return this.api.put<ClassSession>(`/api/v1/sessions/${sessionId}`, body);
  }

  updateSessionStatus(sessionId: number, status: SessionStatus): Observable<ClassSession> {
    return this.api.patch<ClassSession>(`/api/v1/sessions/${sessionId}/status`, { status });
  }

  deleteSession(sessionId: number): Observable<void> {
    return this.api.delete<void>(`/api/v1/sessions/${sessionId}`);
  }
}
