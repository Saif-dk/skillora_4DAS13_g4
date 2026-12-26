import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from './api.service';
import {
  CreatePostRequest,
  ForumCategory,
  ForumComment,
  ForumPost,
  LikeResponse,
  PageResponse,
  UpdatePostRequest
} from '../models/models';

@Injectable({ providedIn: 'root' })
export class ForumService {
  private api = inject(ApiService);

  getCategories(): Observable<ForumCategory[]> {
    return this.api.get<ForumCategory[]>('/api/v1/forum/categories');
  }

  createCategory(name: string, description?: string): Observable<ForumCategory> {
    return this.api.post<ForumCategory>('/api/v1/forum/categories', { name, description });
  }

  listPosts(params?: { page?: number; size?: number; categoryId?: string; search?: string }): Observable<PageResponse<ForumPost>> {
    return this.api.get<PageResponse<ForumPost>>('/api/v1/forum/posts', {
      page: params?.page ?? 0,
      size: params?.size ?? 12,
      categoryId: params?.categoryId || undefined,
      search: params?.search || undefined
    });
  }

  getPost(id: string): Observable<ForumPost> {
    return this.api.get<ForumPost>(`/api/v1/forum/posts/${id}`);
  }

  createPost(body: CreatePostRequest): Observable<ForumPost> {
    return this.api.post<ForumPost>('/api/v1/forum/posts', body);
  }

  updatePost(id: string, body: UpdatePostRequest): Observable<ForumPost> {
    return this.api.put<ForumPost>(`/api/v1/forum/posts/${id}`, body);
  }

  deletePost(id: string): Observable<void> {
    return this.api.delete<void>(`/api/v1/forum/posts/${id}`);
  }

  toggleLike(id: string): Observable<LikeResponse> {
    return this.api.post<LikeResponse>(`/api/v1/forum/posts/${id}/like`, {});
  }

  getComments(postId: string, page = 0, size = 30): Observable<PageResponse<ForumComment>> {
    return this.api.get<PageResponse<ForumComment>>(`/api/v1/forum/posts/${postId}/comments`, { page, size });
  }

  addComment(postId: string, content: string): Observable<ForumComment> {
    return this.api.post<ForumComment>(`/api/v1/forum/posts/${postId}/comments`, { content });
  }

  deleteComment(commentId: string): Observable<void> {
    return this.api.delete<void>(`/api/v1/forum/comments/${commentId}`);
  }

  pinPost(postId: string, pinned: boolean): Observable<ForumPost> {
    return this.api.patch<ForumPost>(`/api/v1/admin/forum/posts/${postId}/pin`, { pinned });
  }

  lockPost(postId: string, locked: boolean): Observable<ForumPost> {
    return this.api.patch<ForumPost>(`/api/v1/admin/forum/posts/${postId}/lock`, { locked });
  }
}
