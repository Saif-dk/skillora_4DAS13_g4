import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { ForumService } from '../../core/services/forum.service';
import { ClassService } from '../../core/services/class.service';
import { ToastService } from '../../core/services/toast.service';
import { Classroom, ForumCategory, ForumPost } from '../../core/models/models';
import { extractErrorMessage, formatDate } from '../../core/utils/format';
import { LoadingStateComponent } from '../../shared/components/loading-state.component';
import { EmptyStateComponent } from '../../shared/components/empty-state.component';

@Component({
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, LoadingStateComponent, EmptyStateComponent],
  template: `
    <section class="page-heading">
      <div>
        <div class="eyebrow">Community</div>
        <h1>Community Forum</h1>
        <p>Ask questions, share insights, and collaborate across classes.</p>
      </div>
      <div class="heading-actions">
        @if (isAdmin()) {
          <button type="button" class="btn btn-outline" (click)="showCategoryForm.set(!showCategoryForm())">
            {{ showCategoryForm() ? 'Close' : '+ Category' }}
          </button>
        }
        <button type="button" class="btn btn-primary" (click)="showPostForm.set(!showPostForm())">
          {{ showPostForm() ? 'Close' : '+ New Discussion' }}
        </button>
      </div>
    </section>

    @if (showCategoryForm() && isAdmin()) {
      <form class="form-panel" [formGroup]="catForm" (ngSubmit)="createCategory()">
        <h3>Create a forum category</h3>
        <div class="form-grid">
          <div class="form-field"><label>Name *</label><input type="text" formControlName="name" placeholder="e.g. General Q&A" /></div>
          <div class="form-field"><label>Description</label><input type="text" formControlName="description" /></div>
        </div>
        <div class="form-actions">
          <button type="button" class="btn btn-quiet" (click)="showCategoryForm.set(false)">Cancel</button>
          <button type="submit" class="btn btn-primary" [disabled]="saving() || catForm.invalid">Create Category</button>
        </div>
      </form>
    }

    @if (showPostForm()) {
      <form class="form-panel" [formGroup]="postForm" (ngSubmit)="createPost()">
        <h3>Start a new discussion</h3>
        <div class="form-grid">
          <div class="form-field full"><label>Title *</label><input type="text" formControlName="title" placeholder="Summarize your question or topic…" /></div>
          <div class="form-field">
            <label>Category *</label>
            <select formControlName="categoryId">
              <option value="">Choose category…</option>
              @for (cat of categories(); track cat.id) {
                <option [value]="cat.id">{{ cat.name }}</option>
              }
            </select>
          </div>
          <div class="form-field">
            <label>Class *</label>
            <select formControlName="classId">
              <option value="">Choose class…</option>
              @for (cl of classes(); track cl.id) {
                <option [value]="cl.id">{{ cl.name }} (#{{ cl.id }})</option>
              }
            </select>
          </div>
          <div class="form-field full"><label>Content *</label><textarea rows="4" formControlName="content" placeholder="Share details, context, or what you've tried…"></textarea></div>
        </div>
        @if (!categories().length || !classes().length) {
          <p class="field-error mt-1">At least one forum category and one class are required before creating a discussion.</p>
        }
        <div class="form-actions">
          <button type="button" class="btn btn-quiet" (click)="showPostForm.set(false)">Cancel</button>
          <button type="submit" class="btn btn-primary" [disabled]="saving() || postForm.invalid">Publish Discussion</button>
        </div>
      </form>
    }

    <div class="toolbar">
      <div class="search-box">
        <span>⌕</span>
        <input type="text" [value]="search()" (input)="search.set($any($event.target).value)" (keyup.enter)="load(0)" placeholder="Search discussions…" />
      </div>
      <select [value]="categoryFilter()" (change)="categoryFilter.set($any($event.target).value); load(0)">
        <option value="">All categories</option>
        @for (cat of categories(); track cat.id) {
          <option [value]="cat.id">{{ cat.name }}</option>
        }
      </select>
      <button type="button" class="btn btn-outline" (click)="load(0)">Search</button>
    </div>

    @if (error()) {
      <div class="alert alert-error"><span>{{ error() }}</span><button type="button" (click)="load(page())">Retry</button></div>
    }

    @if (loading()) {
      <app-loading-state label="Loading discussions…" />
    } @else {
      <div class="forum-list">
        @for (post of posts(); track post.id) {
          <article class="forum-card">
            <div class="forum-avatar">{{ (post.authorEmail || 'S')[0].toUpperCase() }}</div>
            <div class="forum-content">
              <div class="forum-meta">
                <b>{{ post.authorEmail }}</b>
                <span class="status-badge badge-neutral" style="padding: 3px 8px; font-size: 11px;">{{ post.authorRole }}</span>
                <span>·</span>
                <span>{{ post.categoryName || 'General' }}</span>
                <span>·</span>
                <span>Class #{{ post.classId }}</span>
                <span>·</span>
                <span>{{ fmtDate(post.createdAt) }}</span>
                @if (post.pinned) { <span class="status-badge badge-purple" style="margin-left: auto;">Pinned</span> }
                @if (post.locked) { <span class="status-badge badge-danger">Locked</span> }
              </div>
              <h3><a [routerLink]="['/app/forum', post.id]">{{ post.title }}</a></h3>
              <p>{{ post.content.length > 220 ? post.content.slice(0, 220) + '…' : post.content }}</p>
              <div class="forum-actions">
                <button type="button" class="pill-action" [class.liked]="post.likedByMe" (click)="toggleLike(post)">
                  {{ post.likedByMe ? '♥' : '♡' }} {{ post.likesCount }} {{ post.likesCount === 1 ? 'like' : 'likes' }}
                </button>
                <a [routerLink]="['/app/forum', post.id]" class="pill-action">💬 {{ post.commentCount }} comments</a>
                <a [routerLink]="['/app/forum', post.id]" class="action-link">Open thread →</a>
              </div>
            </div>
          </article>
        } @empty {
          <app-empty-state icon="💬" title="No discussions yet" message="Start the conversation by posting a question or sharing an update." />
        }
      </div>

      @if (totalPages() > 1) {
        <div class="pagination">
          <span>Page {{ page() + 1 }} of {{ totalPages() }} ({{ totalElements() }} posts)</span>
          <div class="pagination-controls">
            <button type="button" class="btn btn-outline btn-sm" [disabled]="page() === 0" (click)="load(page() - 1)">Previous</button>
            <button type="button" class="btn btn-outline btn-sm" [disabled]="page() + 1 >= totalPages()" (click)="load(page() + 1)">Next</button>
          </div>
        </div>
      }
    }
  `
})
export class ForumListComponent implements OnInit {
  auth = inject(AuthService);
  private forumApi = inject(ForumService);
  private classApi = inject(ClassService);
  private fb = inject(FormBuilder);
  private toast = inject(ToastService);

  loading = signal(true);
  saving = signal(false);
  error = signal('');
  posts = signal<ForumPost[]>([]);
  categories = signal<ForumCategory[]>([]);
  classes = signal<Classroom[]>([]);
  search = signal('');
  categoryFilter = signal('');
  page = signal(0);
  totalPages = signal(0);
  totalElements = signal(0);
  showPostForm = signal(false);
  showCategoryForm = signal(false);

  readonly fmtDate = formatDate;
  isAdmin = computed(() => this.auth.role() === 'ADMIN');

  postForm = this.fb.nonNullable.group({
    title: ['', [Validators.required, Validators.maxLength(150)]],
    categoryId: ['', Validators.required],
    classId: ['', Validators.required],
    content: ['', Validators.required]
  });

  catForm = this.fb.nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(100)]],
    description: ['']
  });

  ngOnInit(): void {
    void this.loadMeta();
    void this.load(0);
  }

  private async loadMeta(): Promise<void> {
    const [catR, clR] = await Promise.allSettled([
      firstValueFrom(this.forumApi.getCategories()),
      firstValueFrom(this.classApi.list())
    ]);
    if (catR.status === 'fulfilled') this.categories.set(catR.value ?? []);
    if (clR.status === 'fulfilled') this.classes.set(clR.value ?? []);
  }

  async load(pageIndex: number): Promise<void> {
    this.loading.set(true);
    this.error.set('');
    try {
      const res = await firstValueFrom(
        this.forumApi.listPosts({
          page: pageIndex,
          size: 12,
          categoryId: this.categoryFilter() || undefined,
          search: this.search() || undefined
        })
      );
      this.posts.set(res.content ?? []);
      this.page.set(res.page ?? pageIndex);
      this.totalPages.set(res.totalPages ?? 0);
      this.totalElements.set(res.totalElements ?? 0);
    } catch (err) {
      this.error.set(extractErrorMessage(err, 'Could not load forum discussions.'));
    } finally {
      this.loading.set(false);
    }
  }

  async createCategory(): Promise<void> {
    if (this.catForm.invalid) return;
    this.saving.set(true);
    try {
      const raw = this.catForm.getRawValue();
      await firstValueFrom(this.forumApi.createCategory(raw.name, raw.description || undefined));
      this.catForm.reset();
      this.showCategoryForm.set(false);
      this.toast.success('Category created.');
      await this.loadMeta();
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not create category.'));
    } finally {
      this.saving.set(false);
    }
  }

  async createPost(): Promise<void> {
    if (this.postForm.invalid) return;
    this.saving.set(true);
    try {
      const raw = this.postForm.getRawValue();
      await firstValueFrom(
        this.forumApi.createPost({
          title: raw.title,
          content: raw.content,
          categoryId: raw.categoryId,
          classId: Number(raw.classId)
        })
      );
      this.postForm.reset();
      this.showPostForm.set(false);
      this.toast.success('Discussion published.');
      await this.load(0);
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not create discussion.'));
    } finally {
      this.saving.set(false);
    }
  }

  async toggleLike(post: ForumPost): Promise<void> {
    try {
      const res = await firstValueFrom(this.forumApi.toggleLike(post.id));
      this.posts.update(list =>
        list.map(p => (p.id === post.id ? { ...p, likesCount: res.likesCount, likedByMe: res.likedByMe } : p))
      );
    } catch (err) {
      this.toast.error(extractErrorMessage(err, 'Could not update like.'));
    }
  }
}
