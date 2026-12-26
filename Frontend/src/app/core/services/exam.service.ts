import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from './api.service';
import { Exam, ExamQuestion, ExamQuestionRequest, ExamRequest } from '../models/models';

@Injectable({ providedIn: 'root' })
export class ExamService {
  private api = inject(ApiService);

  list(courseId?: string): Observable<Exam[]> {
    return this.api.get<Exam[]>('/api/examens', { courseId: courseId || undefined });
  }

  getById(id: string): Observable<Exam> {
    return this.api.get<Exam>(`/api/examens/${id}`);
  }

  create(body: ExamRequest): Observable<Exam> {
    return this.api.post<Exam>('/api/examens', body);
  }

  update(id: string, body: ExamRequest): Observable<Exam> {
    return this.api.put<Exam>(`/api/examens/${id}`, body);
  }

  publish(id: string): Observable<Exam> {
    return this.api.patch<Exam>(`/api/examens/${id}/publier`);
  }

  delete(id: string): Observable<void> {
    return this.api.delete<void>(`/api/examens/${id}`);
  }

  listQuestions(examId: string): Observable<ExamQuestion[]> {
    return this.api.get<ExamQuestion[]>(`/api/examens/${examId}/questions`);
  }

  addQuestion(examId: string, body: ExamQuestionRequest): Observable<ExamQuestion> {
    return this.api.post<ExamQuestion>(`/api/examens/${examId}/questions`, body);
  }

  updateQuestion(questionId: string, body: ExamQuestionRequest): Observable<ExamQuestion> {
    return this.api.put<ExamQuestion>(`/api/questions/${questionId}`, body);
  }

  deleteQuestion(questionId: string): Observable<void> {
    return this.api.delete<void>(`/api/questions/${questionId}`);
  }
}
