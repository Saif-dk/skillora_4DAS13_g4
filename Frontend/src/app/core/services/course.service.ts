import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from './api.service';
import {
  CourseDetail,
  CourseRequest,
  CourseStatus,
  CourseSummary,
  LessonItem,
  LessonRequest,
  PageResponse,
  ResourceItem,
  ResourceRequest,
  ResourceType
} from '../models/models';

@Injectable({ providedIn: 'root' })
export class CourseService {
  private api = inject(ApiService);

  list(params?: { search?: string; status?: CourseStatus | ''; page?: number; size?: number }): Observable<PageResponse<CourseSummary>> {
    return this.api.get<PageResponse<CourseSummary>>('/api/v1/courses', {
      search: params?.search,
      status: params?.status || undefined,
      page: params?.page ?? 0,
      size: params?.size ?? 12
    });
  }

  getById(id: number | string): Observable<CourseDetail> {
    return this.api.get<CourseDetail>(`/api/v1/courses/${id}`);
  }

  create(body: CourseRequest): Observable<CourseDetail> {
    return this.api.post<CourseDetail>('/api/v1/courses', body);
  }

  update(id: number, body: CourseRequest): Observable<CourseDetail> {
    return this.api.put<CourseDetail>(`/api/v1/courses/${id}`, body);
  }

  publish(id: number): Observable<CourseDetail> {
    return this.api.patch<CourseDetail>(`/api/v1/courses/${id}/publish`);
  }

  unpublish(id: number): Observable<CourseDetail> {
    return this.api.patch<CourseDetail>(`/api/v1/courses/${id}/unpublish`);
  }

  delete(id: number): Observable<void> {
    return this.api.delete<void>(`/api/v1/courses/${id}`);
  }

  listLessons(courseId: number): Observable<LessonItem[]> {
    return this.api.get<LessonItem[]>(`/api/v1/courses/${courseId}/lessons`);
  }

  addLesson(courseId: number, body: LessonRequest): Observable<LessonItem> {
    return this.api.post<LessonItem>(`/api/v1/courses/${courseId}/lessons`, body);
  }

  updateLesson(lessonId: number, body: LessonRequest): Observable<LessonItem> {
    return this.api.put<LessonItem>(`/api/v1/lessons/${lessonId}`, body);
  }

  reorderLesson(lessonId: number, position: number): Observable<LessonItem> {
    return this.api.patch<LessonItem>(`/api/v1/lessons/${lessonId}/reorder?position=${position}`);
  }

  deleteLesson(lessonId: number): Observable<void> {
    return this.api.delete<void>(`/api/v1/lessons/${lessonId}`);
  }

  addCourseResource(courseId: number, body: ResourceRequest): Observable<ResourceItem> {
    return this.api.post<ResourceItem>(`/api/v1/courses/${courseId}/resources`, body);
  }

  addLessonResource(lessonId: number, body: ResourceRequest): Observable<ResourceItem> {
    return this.api.post<ResourceItem>(`/api/v1/lessons/${lessonId}/resources`, body);
  }

  uploadCourseResource(courseId: number, file: File, name?: string, type?: ResourceType): Observable<ResourceItem> {
    const form = new FormData();
    form.append('file', file);
    if (name) form.append('name', name);
    if (type) form.append('type', type);
    return this.api.post<ResourceItem>(`/api/v1/courses/${courseId}/resources/upload`, form);
  }

  uploadLessonResource(lessonId: number, file: File, name?: string, type?: ResourceType): Observable<ResourceItem> {
    const form = new FormData();
    form.append('file', file);
    if (name) form.append('name', name);
    if (type) form.append('type', type);
    return this.api.post<ResourceItem>(`/api/v1/lessons/${lessonId}/resources/upload`, form);
  }

  deleteResource(resourceId: number): Observable<void> {
    return this.api.delete<void>(`/api/v1/resources/${resourceId}`);
  }
}
