import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { ForumService } from '../../core/services/forum.service';
import { ToastService } from '../../core/services/toast.service';
import { ForumComment, ForumPost } from '../../core/models/models';
import { extractErrorMessage, formatDate } from '../../core/utils/format';
import { LoadingStateComponent } from '../../shared/components/loading-state.component';
import { ConfirmModalComponent } from '../../shared/components/confirm-modal.component';

@Component({
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, LoadingStateComponent, ConfirmModalComponent],
  template: `
    <a routerLink="/app/forum" class="back-link">← Back to forum</a>

    @if (loading()) {
      <app-loading-state label="Loading discussion…" />
    } @else if (error()) {
      <div class="alert alert-error"><span>{{ error() }}</span><button type="button" (click)="load()">Retry</button></div>
    } @else {
      @if (post(); as p) {
      <article class="panel mb-3">
        <div class="forum-meta mb-2">
          <b>{{ p.authorEmail }}</b>
          <span class="status-badge badge-neutral" style="padding: 3px 8px; font-size: 11px;">{{ p.authorRole }}</span>
          <span>·</span>
          <span>{{ p.categoryName || 'General' }}</span>
          <span>·</span>
          <span>Class #{{ p.classId }}</span>
          <span>·</span>
          <span>{{ fmtDate(p.createdAt) }}</span>
          @if (p.pinned) { <span class="status-badge badge-purple" style="margin-left: auto;">Pinned</span> }
          @if (p.locked) { <span class="status-badge badge-danger">Locked</span> }
        </div>

        @if (editing()) {
          <form [formGroup]="editForm" (ngSubmit)="saveEdit()" class="mt-2">
            <div class="form-field mb-2"><label>Title *</label><input type="text" formControlName="title" /></div>
            <div class="form-field mb-2"><label>Content *</label><textarea rows="4" formControlName="content"></textarea></div>
            <div class="form-actions">
              <button type="button" class="btn btn-quiet" (click)="editing.set(false)">Cancel</button>
              <button type="submit" class="btn btn-primary" [disabled]="saving() || editForm.invalid">Save Changes</button>
            </div>
          </form>
        } @else {
          <h1 style="font-size: 28px; letter-spacing: -0.6px; margin-bottom: 12px;">{{ p.title }}</h1>
          <p style="font-size: 16px; line-height: 1.7; color: var(--ink-secondary); white-space: pre-line;">{{ p.content }}</p>
        }

        <div class="forum-actions" style="flex-wrap: wrap; border-top: 1px solid var(--line); padding-top: 16px;">
          <button type="button" class="pill-action" [class.liked]="p.likedByMe" (click)="toggleLike()">
            {{ p.likedByMe ? '♥' : '♡' }} {{ p.likesCount }} {{ p.likesCount === 1 ? 'like' : 'likes' }}
          </button>
          @if (canEditPost()) {
            <button type="button" class="action-link" (click)="startEdit()">Edit post</button>
            <button type="button" class="action-link danger" (click)="deletePostOpen.set(true)">Delete post</button>
          }
          @if (isAdmin()) {
            <button type="button" class="btn btn-outline btn-sm" (click)="togglePin()">{{ p.pinned ? 'Unpin' : 'Pin' }}</button>
            <button type="button" class="btn btn-outline btn-sm" (click)="toggleLock()">{{ p.locked ? 'Unlock' : 'Lock' }}</button>
          }
        </div>
      </article>

      <section class="panel">
        <div class="panel-head">
          <div><div class="eyebrow">Replies</div><h3>Comments ({{ comments().length }})</h3></div>
        </div>

        <div style="display: flex; flex-direction: column; gap: 12px; margin-bottom: 22px;">
          @for (c of comments(); track c.id) {
            <div class="reply-card" [class.admin-reply]="c.authorRole === 'ADMIN'">
              <div class="flex-between mb-2" style="margin-bottom: 6px;">
                <div class="forum-meta">
                  <b>{{ c.authorEmail }}</b>
                  <span class="status-badge badge-neutral" style="padding: 2px 8px; font-size: 10.5px;">{{ c.authorRole }}</span>
                  <span>·</span>
                  <span>{{ fmtDate(c.createdAt) }}</span>
                </div>
                @if (canDeleteComment(c)) {
                  <button type="button" class="action-link danger" (click)="deleteComment(c.id)">Delete</button>
                }
              </div>
              <p style="font-size: 15px; line-height: 1.6; white-space: pre-line;">{{ c.content }}</p>
            </div>
          } @empty {
            <p class="muted">No replies yet. Be the first to comment.</p>
          }
        </div>

        @if (!p.locked) {
          <form [formGroup]="commentForm" (ngSubmit)="addComment()">
            <div class="form-field">
              <label for="comment">Add a reply</label>
              <textarea id="comment" rows="3" formControlName="content" placeholder="Write a helpful reply…"></textarea>
            </div>
            <div class="form-actions">
              <button type="submit" class="btn btn-primary" [disabled]="saving() || commentForm.invalid">
                {{ saving() ? 'Posting…' : 'Post Reply' }}
              </button>
            </div>
          </form>
        } @else {
          <div class="info-banner warning" style="margin-bottom: 0;">
            <div><b>This discussion is locked</b><p>New replies cannot be added to a locked thread.</p></div>
          </div>
        }
      </section>
    }
    }

    <app-confirm-modal
      [open]="deletePostOpen()"
      title="Delete discussion?"
      message="This will permanently delete this post and all its comments."
      confirmLabel="Delete post"
      [danger]="true"
      (confirmed)="confirmDeletePost()"
      (cancelled)="deletePostOpen.set(false)"
    />
  `
})
export class ForumDetailComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  auth = inject(AuthService);
  private forumApi = inject(ForumService);
  private fb = inject(FormBuilder);
  private toast = inject(ToastService);

  loading = signal(true);
  saving = signal(false);
  editing = signal(false);
  error = signal('');
  post = signal<ForumPost | null>(null);
  comments = signal<ForumComment[]>([]);
  deletePostOpen = signal(false);

  readonly fmtDate = formatDate;
  isAdmin = computed(() => this.auth.role() === 'ADMIN');

  canEditPost = computed(() => {
    const p = this.post();
    const u = this.auth.user();
    if (!p || !u) return false;
    return this.isAdmin() || (p.authorId === u.id && !p.locked);
  });

  editForm = this.fb.nonNullable.group({
    title: ['', [Validators.required, Validators.maxLength(150)]],
    content: ['', Validators.required]
  });

  commentForm = this.fb.nonNullable.group({
    content: ['', Validators.required]
  });

  private postId = '';

  ngOnInit(): void {
    this.route.paramMap.subscribe(params => {
      this.postId = params.get('id') ?? '';
      void this.load();
    });
  }

  async load(): Promise<void> {
    this.loading.set(true);
    this.error.set('');
    try {
      const [post, commentsRes] = await Promise.all([
        firstValueFrom(this.forumApi.getPost(this.postId)),
        firstValueFrom(this.forumApi.getComments(this.postId, 0, 50))
      ]);
      this.post.set(post);
      this.comments.set(commentsRes.content ?? []);
    } catch (err) {
      this.error.set(extractErrorMessage(err, 'Could not load discussion.'));
    } finally {
      this.loading.set(false);
    }
  }

  canDeleteComment(c: ForumComment): boolean {
    return this.isAdmin() || c.authorId === this.auth.user()?.id;
  }

  startEdit(): void {
    const p = this.post();
    if (!p) return;
    this.editForm.patchValue({ title: p.title, content: p.content });
    this.editing.set(true);
  }

  async saveEdit(): Promise<void> {
    if (this.editForm.invalid) return;
    this.saving.set(true);
    try {
      const updated = await firstValueFrom(this.forumApi.updatePost(this.postId, this.editForm.getRawValue()));
      this.post.set(updated);
      this.editing.set(false);
      this.toast.success('Discussion updated.');
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not update post.'));
    } finally {
      this.saving.set(false);
    }
  }

  async confirmDeletePost(): Promise<void> {
    try {
      await firstValueFrom(this.forumApi.deletePost(this.postId));
      this.deletePostOpen.set(false);
      this.toast.success('Discussion deleted.');
      await this.router.navigate(['/app/forum']);
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not delete post.'));
    }
  }

  async toggleLike(): Promise<void> {
    const p = this.post();
    if (!p) return;
    try {
      const res = await firstValueFrom(this.forumApi.toggleLike(p.id));
      this.post.set({ ...p, likesCount: res.likesCount, likedByMe: res.likedByMe });
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not update like.'));
    }
  }

  async togglePin(): Promise<void> {
    const p = this.post();
    if (!p) return;
    try {
      const updated = await firstValueFrom(this.forumApi.pinPost(p.id, !p.pinned));
      this.post.set(updated);
      this.toast.success(updated.pinned ? 'Post pinned.' : 'Post unpinned.');
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not update pin state.'));
    }
  }

  async toggleLock(): Promise<void> {
    const p = this.post();
    if (!p) return;
    try {
      const updated = await firstValueFrom(this.forumApi.lockPost(p.id, !p.locked));
      this.post.set(updated);
      this.toast.success(updated.locked ? 'Post locked.' : 'Post unlocked.');
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not update lock state.'));
    }
  }

  async addComment(): Promise<void> {
    if (this.commentForm.invalid) return;
    this.saving.set(true);
    try {
      await firstValueFrom(this.forumApi.addComment(this.postId, this.commentForm.getRawValue().content));
      this.commentForm.reset();
      this.toast.success('Reply added.');
      await this.load();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not post reply.'));
    } finally {
      this.saving.set(false);
    }
  }

  async deleteComment(commentId: string): Promise<void> {
    try {
      await firstValueFrom(this.forumApi.deleteComment(commentId));
      this.comments.update(list => list.filter(c => c.id !== commentId));
      this.toast.success('Comment deleted.');
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not delete comment.'));
    }
  }
}
