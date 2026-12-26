import { Component, OnInit, inject, signal, computed } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { ApiService } from '../../core/services/api.service';
import { AuthService } from '../../core/auth/auth.service';
import { UserProfile } from '../../core/models/models';

@Component({
  standalone: true,
  imports: [FormsModule, RouterLink],
  template: `
    <section class="page-heading">
      <div>
        <div class="eyebrow">{{ eyebrow() }}</div>
        <h1>{{ title() }}</h1>
        <p>{{ description() }}</p>
      </div>
      <div class="heading-actions">
        @if (section() === 'courses' && canTeach()) { <button class="btn btn-primary" (click)="showCourseForm.set(!showCourseForm())">＋ Create course</button> }
        @if (section() === 'complaints' && auth.role() !== 'ADMIN') { <button class="btn btn-primary" (click)="showComplaintForm.set(!showComplaintForm())">＋ New ticket</button> }
        @if (section() === 'forum') { <button class="btn btn-primary" (click)="showPostForm.set(!showPostForm())">＋ New discussion</button> }
        @if (section() === 'classes' && canTeach()) { <button class="btn btn-primary" (click)="showClassForm.set(!showClassForm())">＋ Create class</button> }
      </div>
    </section>

    @if (error()) { <div class="alert alert-error"><b>Couldn't load this section.</b> {{ error() }} <button (click)="load()">Try again</button></div> }
    @if (notice()) { <div class="alert alert-success">{{ notice() }} <button (click)="notice.set('')">×</button></div> }
    @if (loading()) { <div class="loading-panel"><span class="spinner"></span><p>Loading your workspace…</p></div> }

    @if (!loading() && section() === 'dashboard') {
      <div class="welcome-banner">
        <div><div class="eyebrow">YOUR SPACE TO GROW</div><h2>Welcome back, {{ auth.user()?.firstName || 'there' }} <span>✦</span></h2><p>Pick up where you left off. Your next step is closer than you think.</p></div>
        <div class="welcome-art"><span>✳</span><i>↗</i><b>SKILLORA</b></div>
      </div>
      <div class="stat-grid">
        <article class="stat-card"><div class="stat-label">Your role</div><div class="stat-value stat-text">{{ auth.role() }}</div><div class="stat-foot"><span class="stat-dot"></span> Account active</div></article>
        <article class="stat-card"><div class="stat-label">Available courses</div><div class="stat-value">{{ countOf('courses') }}</div><div class="stat-foot">Explore what's possible</div></article>
        <article class="stat-card"><div class="stat-label">{{ auth.role() === 'ADMIN' ? 'Open complaints' : 'Your support tickets' }}</div><div class="stat-value">{{ countOf('complaints') }}</div><div class="stat-foot">Support at your side</div></article>
        <article class="stat-card"><div class="stat-label">Community posts</div><div class="stat-value">{{ countOf('posts') }}</div><div class="stat-foot">Ideas worth sharing</div></article>
      </div>
      <div class="dashboard-grid">
        <article class="panel panel-main"><div class="panel-head"><div><div class="eyebrow">A GOOD PLACE TO START</div><h3>Explore your workspace</h3></div><span class="panel-decoration">✧</span></div>
          <div class="quick-grid">
            <a routerLink="/app/courses"><span class="quick-icon lavender">▤</span><b>Discover courses</b><small>Find something new to learn</small><span class="quick-arrow">↗</span></a>
            <a routerLink="/app/classes"><span class="quick-icon peach">♧</span><b>Explore classes</b><small>Find your learning community</small><span class="quick-arrow">↗</span></a>
            <a routerLink="/app/forum"><span class="quick-icon mint">◌</span><b>Join the conversation</b><small>Share ideas and ask questions</small><span class="quick-arrow">↗</span></a>
            <a routerLink="/app/profile"><span class="quick-icon butter">◎</span><b>Update your profile</b><small>Keep your details up to date</small><span class="quick-arrow">↗</span></a>
          </div>
        </article>
        <article class="panel side-note"><div class="eyebrow">A LITTLE REMINDER</div><div class="note-star">✳</div><h3>Progress is built one step at a time.</h3><p>Make room for curiosity. Consistency will do the rest.</p><span class="note-signature">THE SKILLORA WAY</span></article>
      </div>
    }

    @if (!loading() && section() === 'courses') {
      <div class="toolbar"><div class="search-box"><span>⌕</span><input [(ngModel)]="search" placeholder="Search courses…" (keyup.enter)="load()"></div><select [(ngModel)]="statusFilter" (change)="load()"><option value="">All statuses</option><option value="PUBLISHED">Published</option><option value="DRAFT">Draft</option></select><button class="btn btn-outline" (click)="load()">Search</button></div>
      @if (showCourseForm()) { <form class="form-panel" (ngSubmit)="createCourse()"><h3>Create a course</h3><div class="form-grid"><label>Course title<input required [(ngModel)]="courseForm.title" name="title"></label><label>Category<input [(ngModel)]="courseForm.category" name="category"></label><label>Level<select [(ngModel)]="courseForm.level" name="level"><option>BEGINNER</option><option>INTERMEDIATE</option><option>ADVANCED</option></select></label><label>Price<input type="number" min="0" [(ngModel)]="courseForm.price" name="price"></label><label class="full">Description<textarea rows="3" [(ngModel)]="courseForm.description" name="description"></textarea></label></div><div class="form-actions"><button type="button" class="btn btn-quiet" (click)="showCourseForm.set(false)">Cancel</button><button class="btn btn-primary" [disabled]="saving()">Save draft</button></div><small class="muted">New courses are created as drafts. Publish them when ready.</small></form> }
      <div class="content-grid">
        @for (item of items(); track item.id ?? $index) {
          <article class="course-card"><div class="course-art" [class]="'course-art tone-' + ($index % 4)"><span>{{ courseGlyph($index) }}</span><small>{{ item.category || 'SKILLORA COURSE' }}</small></div><div class="course-body"><div class="card-meta"><span class="status-pill" [class]="'status-' + (item.status || 'published').toLowerCase()">{{ item.status || 'Available' }}</span><span>{{ item.level || 'All levels' }}</span></div><h3>{{ item.title || item.name || 'Untitled course' }}</h3><p>{{ item.description || 'Explore this course and discover what you can learn.' }}</p><div class="course-footer"><b>{{ item.price != null ? (item.price + ' ' + (item.currency || 'TND')) : 'Explore course' }}</b>@if (auth.role() === 'STUDENT') { <button class="small-action" (click)="openCourse(item)">View course ↗</button> } @else { <button class="small-action" (click)="publishCourse(item)">{{ item.status === 'PUBLISHED' ? 'Unpublish' : 'Publish' }} ↗</button> }</div></div></article>
        } @empty { <div class="empty-state"><span>▤</span><h3>No courses found</h3><p>Try another search, or create your first course.</p></div> }
      </div>
    }

    @if (!loading() && (section() === 'classes' || section() === 'learning')) {
      @if (showClassForm()) { <form class="form-panel" (ngSubmit)="createClass()"><h3>Create a class</h3><div class="form-grid"><label>Class name<input required [(ngModel)]="classForm.name" name="name"></label><label>Course ID<input required [(ngModel)]="classForm.courseId" name="courseId"></label><label>Capacity<input required type="number" min="1" [(ngModel)]="classForm.capacity" name="capacity"></label><label>Instructor ID<input required [(ngModel)]="classForm.instructorId" name="instructorId" [value]="auth.user()?.id"></label><label class="full">Description<textarea [(ngModel)]="classForm.description" name="description"></textarea></label></div><div class="form-actions"><button type="button" class="btn btn-quiet" (click)="showClassForm.set(false)">Cancel</button><button class="btn btn-primary">Create class</button></div></form> }
      <div class="table-panel"><div class="panel-head"><div><div class="eyebrow">LEARNING TOGETHER</div><h3>{{ section() === 'learning' ? 'Your enrollments' : 'Available classes' }}</h3></div><span class="count-chip">{{ items().length }} records</span></div>
        @if (items().length) { <div class="data-table"><div class="table-row table-header"><span>CLASS</span><span>COURSE</span><span>CAPACITY</span><span>STATUS</span><span>ACTION</span></div>@for (item of items(); track item.id ?? $index) { <div class="table-row"><span><b>{{ item.name || ('Class ' + item.id) }}</b><small>{{ item.description || 'Learn together' }}</small></span><span>{{ item.courseId || item.courseName || '—' }}</span><span>{{ item.capacity ?? '—' }}</span><span><span class="status-pill">{{ item.status || 'OPEN' }}</span></span><span>@if (auth.role() === 'STUDENT') { <button class="small-action" (click)="enroll(item)">Enroll ↗</button> } @else { <button class="small-action" (click)="viewClass(item)">View ↗</button> }</span></div> }</div> }
        @else { <div class="empty-state"><span>♧</span><h3>No classes to show</h3><p>Classes will appear here when they're available.</p></div> }
      </div>
    }

    @if (!loading() && section() === 'payments') {
      <div class="info-banner"><span>ⓘ</span><div><b>Secure payment requests</b><p>Payments are submitted to the platform for processing. This project currently uses an approval workflow, not a card checkout form.</p></div></div>
      <div class="table-panel"><div class="panel-head"><div><div class="eyebrow">PAYMENT ACTIVITY</div><h3>{{ auth.role() === 'ADMIN' ? 'Payment requests' : 'Your payments' }}</h3></div><span class="count-chip">{{ items().length }} records</span></div>
        @if (items().length) { <div class="data-table"><div class="table-row table-header"><span>PAYMENT</span><span>AMOUNT</span><span>METHOD</span><span>STATUS</span><span>DETAILS</span></div>@for (item of items(); track item.id ?? $index) { <div class="table-row"><span><b>#{{ item.id }}</b><small>{{ item.createdAt || item.requestedAt || '—' }}</small></span><span>{{ item.amount ?? '—' }} {{ item.currency || 'TND' }}</span><span>{{ item.method || item.paymentMethod || '—' }}</span><span><span class="status-pill">{{ item.status || '—' }}</span></span><span><button class="small-action" (click)="viewPayment(item)">View ↗</button></span></div> }</div> } @else { <div class="empty-state"><span>◫</span><h3>No payment records yet</h3><p>Payment requests and their status will appear here.</p></div> }
      </div>
    }

    @if (!loading() && section() === 'complaints') {
      @if (showComplaintForm()) { <form class="form-panel" (ngSubmit)="createComplaint()"><h3>Tell us how we can help</h3><div class="form-grid"><label>Subject<input required [(ngModel)]="complaintForm.subject" name="subject"></label><label>Category<select required [(ngModel)]="complaintForm.categoryId" name="categoryId"><option value="">Choose a category</option>@for (cat of categories(); track cat.id) { <option [value]="cat.id">{{ cat.name }}</option> }</select></label><label class="full">Description<textarea required rows="4" [(ngModel)]="complaintForm.description" name="description"></textarea></label></div><div class="form-actions"><button type="button" class="btn btn-quiet" (click)="showComplaintForm.set(false)">Cancel</button><button class="btn btn-primary" [disabled]="saving()">Submit ticket</button></div></form> }
      <div class="table-panel"><div class="panel-head"><div><div class="eyebrow">SUPPORT CENTER</div><h3>{{ auth.role() === 'ADMIN' ? 'All support tickets' : 'Your support tickets' }}</h3></div><span class="count-chip">{{ items().length }} tickets</span></div>
        @if (items().length) { <div class="data-table"><div class="table-row table-header"><span>SUBJECT</span><span>CATEGORY</span><span>CREATED</span><span>STATUS</span><span>ACTION</span></div>@for (item of items(); track item.id ?? $index) { <div class="table-row"><span><b>{{ item.subject }}</b><small>{{ item.description }}</small></span><span>{{ item.categoryName || item.category?.name || '—' }}</span><span>{{ item.createdAt || '—' }}</span><span><span class="status-pill">{{ item.status }}</span></span><span>@if (auth.role() === 'ADMIN') { <button class="small-action" (click)="assignComplaint(item)">Assign ↗</button> } @else { <button class="small-action" (click)="replyComplaint(item)">Reply ↗</button> }</span></div> }</div> } @else { <div class="empty-state"><span>♡</span><h3>All clear for now</h3><p>Your support conversations will appear here.</p></div> }
      </div>
    }

    @if (!loading() && section() === 'forum') {
      @if (showPostForm()) { <form class="form-panel" (ngSubmit)="createPost()"><h3>Start a discussion</h3><div class="form-grid"><label class="full">Title<input required [(ngModel)]="postForm.title" name="title"></label><label class="full">Your post<textarea required rows="4" [(ngModel)]="postForm.content" name="content"></textarea></label></div><div class="form-actions"><button type="button" class="btn btn-quiet" (click)="showPostForm.set(false)">Cancel</button><button class="btn btn-primary">Publish discussion</button></div></form> }
      <div class="forum-list">@for (item of items(); track item.id ?? $index) { <article class="forum-card"><div class="forum-avatar">{{ (item.authorName || item.author?.name || 'S').slice(0,1) }}</div><div class="forum-content"><div class="forum-meta"><b>{{ item.authorName || item.author?.name || 'Skillora member' }}</b><span>·</span><span>{{ item.createdAt || 'Recently' }}</span>@if (item.pinned) { <span class="pinned">PINNED</span> }</div><h3>{{ item.title }}</h3><p>{{ item.content }}</p><div class="forum-actions"><button (click)="likePost(item)">♡ {{ item.likeCount ?? item.likes ?? 0 }} likes</button><button (click)="loadComments(item)">▤ {{ item.commentCount ?? 0 }} comments</button></div></div></article> } @empty { <div class="empty-state"><span>◌</span><h3>Start the conversation</h3><p>Ask a question, share an idea, or celebrate a win.</p></div> }</div>
    }

    @if (!loading() && section() === 'exams') {
      <div class="table-panel"><div class="panel-head"><div><div class="eyebrow">CHECK YOUR KNOWLEDGE</div><h3>Available exams</h3></div><span class="count-chip">{{ items().length }} exams</span></div>
        @if (items().length) { <div class="data-table"><div class="table-row table-header"><span>EXAM</span><span>COURSE</span><span>STATUS</span><span>QUESTIONS</span><span>ACTION</span></div>@for (item of items(); track item.id ?? $index) { <div class="table-row"><span><b>{{ item.titre || item.title || item.name }}</b><small>{{ item.description || 'Assessment' }}</small></span><span>{{ item.courseId || '—' }}</span><span><span class="status-pill">{{ item.statut || item.status || '—' }}</span></span><span>{{ item.questions?.length ?? '—' }}</span><span><button class="small-action" (click)="viewExam(item)">View details ↗</button></span></div> }</div> } @else { <div class="empty-state"><span>▧</span><h3>No exams available</h3><p>Published assessments will appear here.</p></div> }
      </div>
    }

    @if (!loading() && section() === 'users') {
      <div class="toolbar"><div class="search-box"><span>⌕</span><input [(ngModel)]="search" placeholder="Search users…" (keyup.enter)="load()"></div><select [(ngModel)]="roleFilter" (change)="load()"><option value="">All roles</option><option>STUDENT</option><option>TEACHER</option><option>ADMIN</option></select><button class="btn btn-outline" (click)="load()">Filter</button></div>
      <div class="table-panel"><div class="panel-head"><div><div class="eyebrow">PLATFORM DIRECTORY</div><h3>People on Skillora</h3></div><span class="count-chip">{{ items().length }} users</span></div>
        <div class="data-table"><div class="table-row table-header"><span>USER</span><span>EMAIL</span><span>ROLE</span><span>STATUS</span><span>CREATED</span></div>@for (item of items(); track item.id) { <div class="table-row"><span><b>{{ item.firstName }} {{ item.lastName }}</b><small>{{ item.id }}</small></span><span>{{ item.email }}</span><span><span class="status-pill">{{ item.role }}</span></span><span>{{ item.status }}</span><span>{{ item.createdAt || '—' }}</span></div> }</div>
      </div>
    }

    @if (!loading() && section() === 'profile') {
      <div class="profile-layout"><div class="profile-hero"><div class="profile-avatar-large">{{ initials() }}</div><h2>{{ auth.user()?.firstName }} {{ auth.user()?.lastName }}</h2><p>{{ auth.user()?.email }}</p><span class="role-chip">{{ auth.role() }}</span></div>
        <form class="form-panel profile-form" (ngSubmit)="saveProfile()"><div class="panel-head"><div><div class="eyebrow">YOUR ACCOUNT</div><h3>Personal information</h3></div></div><div class="form-grid"><label>First name<input required [(ngModel)]="profileForm.firstName" name="firstName"></label><label>Last name<input required [(ngModel)]="profileForm.lastName" name="lastName"></label><label class="full">Email address<input disabled [value]="auth.user()?.email"></label><label>Account role<input disabled [value]="auth.role()"></label><label>Account status<input disabled [value]="auth.user()?.status || 'ACTIVE'"></label></div><div class="form-actions"><button class="btn btn-primary" [disabled]="saving()">Save changes</button></div></form>
      </div>
      <div class="danger-zone"><div><b>Delete your account</b><p>This starts the account deletion process across Skillora services. Admin accounts cannot self-delete.</p></div><button class="btn btn-danger" [disabled]="auth.role() === 'ADMIN'" (click)="deleteAccount()">Request account deletion</button></div>
    }

    @if (!loading() && section() === 'refunds') {
      <div class="table-panel"><div class="panel-head"><div><div class="eyebrow">PAYMENT OPERATIONS</div><h3>Refund requests</h3></div><span class="count-chip">{{ items().length }} requests</span></div>
        @if (items().length) { <div class="data-table"><div class="table-row table-header"><span>REQUEST</span><span>PAYMENT</span><span>REASON</span><span>STATUS</span><span>DECISION</span></div>@for (item of items(); track item.id) { <div class="table-row"><span><b>#{{ item.id }}</b><small>{{ item.requestedAt }}</small></span><span>{{ item.paymentId }}</span><span>{{ item.reason }}</span><span>{{ item.status }}</span><span><button class="small-action" (click)="decideRefund(item, true)">Approve</button> <button class="small-action danger-text" (click)="decideRefund(item, false)">Reject</button></span></div> }</div> } @else { <div class="empty-state"><span>↻</span><h3>No refund requests</h3><p>Refund decisions will be listed here.</p></div> }
      </div>
    }

    @if (!loading() && !knownSection()) { <div class="empty-state"><span>✧</span><h3>This space is coming together</h3><p>Choose a section from the navigation to continue.</p><a routerLink="/app/dashboard" class="text-link">Back to overview ↗</a></div> }
  `
})
export class WorkspaceComponent implements OnInit {
  private route = inject(ActivatedRoute);
  api = inject(ApiService);
  auth = inject(AuthService);
  section = signal('dashboard');
  items = signal<any[]>([]);
  categories = signal<any[]>([]);
  loading = signal(false);
  saving = signal(false);
  error = signal('');
  notice = signal('');
  search = '';
  statusFilter = '';
  roleFilter = '';
  showCourseForm = signal(false);
  showComplaintForm = signal(false);
  showPostForm = signal(false);
  showClassForm = signal(false);
  courseForm: any = { title: '', description: '', category: '', level: 'BEGINNER', price: 0, currency: 'TND' };
  complaintForm: any = { subject: '', description: '', categoryId: '' };
  postForm: any = { title: '', content: '' };
  classForm: any = { name: '', description: '', courseId: '', instructorId: '', capacity: 20 };
  profileForm: any = { firstName: '', lastName: '' };
  private readonly known = ['dashboard','courses','learning','classes','payments','complaints','forum','exams','users','profile','refunds'];
  knownSection = computed(() => this.known.includes(this.section()));
  canTeach = computed(() => this.auth.hasRole('TEACHER','ADMIN'));
  title = computed(() => ({
    dashboard: 'Your learning, your way.', courses: 'Explore what’s possible.', learning: 'Your learning journey.',
    classes: 'Find your people.', payments: 'Payments & invoices.', complaints: 'We’re here to help.',
    forum: 'Ideas grow together.', exams: 'Ready to put it to the test?', users: 'Manage your community.',
    profile: 'Make this space yours.', refunds: 'Refund management.'
  } as Record<string,string>)[this.section()] ?? 'Your workspace');
  description = computed(() => ({
    dashboard: 'A little progress each day adds up to big results.', courses: 'Discover courses and build skills that move you forward.',
    learning: 'Keep track of your active and pending enrollments.', classes: 'Explore classes, sessions, and learning communities.',
    payments: 'A clear view of your payment activity.', complaints: 'Questions, feedback, or a problem? Let’s work through it.',
    forum: 'Ask questions, exchange ideas, and learn from each other.', exams: 'Review the assessments available to you.',
    users: 'A clear view of the people who make Skillora.', profile: 'Your information, preferences, and account details.',
    refunds: 'Review and process refund requests.'
  } as Record<string,string>)[this.section()] ?? '');
  eyebrow = computed(() => this.section() === 'dashboard' ? 'GOOD TO SEE YOU AGAIN' : 'SKILLORA / ' + this.section().toUpperCase());
  countOf(key: string): number { return key === 'courses' ? this.items().length : this.items().length; }
  initials(): string { return `${this.auth.user()?.firstName?.[0] ?? 'S'}${this.auth.user()?.lastName?.[0] ?? 'K'}`.toUpperCase(); }

  ngOnInit(): void {
    this.route.paramMap.subscribe(params => {
      this.section.set(params.get('section') ?? 'dashboard');
      this.error.set('');
      this.notice.set('');
      this.load();
    });
  }

  async load(): Promise<void> {
    this.loading.set(true); this.error.set(''); this.items.set([]);
    const section = this.section();
    try {
      if (section === 'dashboard') {
        const results = await Promise.allSettled([
          firstValueFrom(this.api.get<any>('/api/v1/courses', { page: 0, size: 6, status: 'PUBLISHED' })),
          firstValueFrom(this.api.get<any>('/api/v1/complaints')),
          firstValueFrom(this.api.get<any>('/api/v1/forum/posts', { page: 0, size: 6 }))
        ]);
        const all = results.flatMap(r => r.status === 'fulfilled' ? this.asArray(r.value) : []);
        this.items.set(all);
      } else if (section === 'courses') {
        const data = await firstValueFrom(this.api.get<any>('/api/v1/courses', { search: this.search, status: this.statusFilter || undefined, page: 0, size: 30 }));
        this.items.set(this.asArray(data));
      } else if (section === 'classes') {
        const data = await firstValueFrom(this.api.get<any>('/api/v1/classes'));
        this.items.set(this.asArray(data));
      } else if (section === 'learning') {
        const data = await firstValueFrom(this.api.get<any>('/api/v1/enrollments', { studentId: this.auth.user()?.id }));
        this.items.set(this.asArray(data));
      } else if (section === 'payments') {
        const data = await firstValueFrom(this.api.get<any>('/api/payments', this.auth.role() === 'ADMIN' ? {} : { studentId: this.auth.user()?.id, page: 0, size: 30 }));
        this.items.set(this.asArray(data));
      } else if (section === 'complaints') {
        const requests: Promise<any>[] = [firstValueFrom(this.api.get<any>(this.auth.role() === 'ADMIN' ? '/api/v1/admin/complaints' : '/api/v1/complaints'))];
        if (this.auth.role() !== 'ADMIN') requests.push(firstValueFrom(this.api.get<any>('/api/v1/complaint-categories')));
        const results = await Promise.all(requests);
        this.items.set(this.asArray(results[0]));
        if (results[1]) this.categories.set(this.asArray(results[1]));
      } else if (section === 'forum') {
        const data = await firstValueFrom(this.api.get<any>('/api/v1/forum/posts', { page: 0, size: 30, search: this.search || undefined }));
        this.items.set(this.asArray(data));
      } else if (section === 'exams') {
        const data = await firstValueFrom(this.api.get<any>('/api/examens'));
        this.items.set(this.asArray(data));
      } else if (section === 'users') {
        const data = await firstValueFrom(this.api.get<any>('/api/v1/admin/users', { q: this.search, role: this.roleFilter || undefined }));
        this.items.set(this.asArray(data));
      } else if (section === 'refunds') {
        const data = await firstValueFrom(this.api.get<any>('/api/refund-requests'));
        this.items.set(this.asArray(data));
      } else if (section === 'profile') {
        await this.auth.refreshProfile();
        this.profileForm = { firstName: this.auth.user()?.firstName ?? '', lastName: this.auth.user()?.lastName ?? '' };
      }
    } catch (err: any) {
      this.error.set(err?.error?.message || err?.message || 'The service may be unavailable. Check that the backend services and API Gateway are running.');
    } finally { this.loading.set(false); }
  }

  private asArray(value: any): any[] {
    if (Array.isArray(value)) return value;
    if (Array.isArray(value?.content)) return value.content;
    if (Array.isArray(value?.items)) return value.items;
    if (Array.isArray(value?.data)) return value.data;
    return [];
  }
  courseGlyph(index: number): string { return ['✳','◈','⌘','✦'][index % 4]; }

  async createCourse(): Promise<void> {
    await this.perform(async () => {
      await firstValueFrom(this.api.post('/api/v1/courses', this.courseForm));
      this.showCourseForm.set(false); this.courseForm = { title:'',description:'',category:'',level:'BEGINNER',price:0,currency:'TND' };
      this.notice.set('Course created as a draft.'); await this.load();
    });
  }
  async publishCourse(item: any): Promise<void> {
    await this.perform(async () => {
      const path = `/api/v1/courses/${item.id}/${item.status === 'PUBLISHED' ? 'unpublish' : 'publish'}`;
      await firstValueFrom(this.api.patch(path));
      this.notice.set('Course status updated.'); await this.load();
    });
  }
  openCourse(item: any): void {
    this.notice.set(`${item.title || 'Course'} selected. Course detail endpoint is available from the catalog service; open the course record to view its lessons.`);
  }
  async enroll(item: any): Promise<void> {
    await this.perform(async () => {
      await firstValueFrom(this.api.post(`/api/v1/classes/${item.id}/enrollments`, {}));
      this.notice.set('Enrollment request created. Its initial status is pending payment.');
      await this.load();
    });
  }
  viewClass(item: any): void { this.notice.set(`Class ${item.name || item.id} selected. Sessions are available from the class sessions endpoint.`); }
  async createClass(): Promise<void> {
    await this.perform(async () => {
      await firstValueFrom(this.api.post('/api/v1/classes', this.classForm));
      this.showClassForm.set(false); this.notice.set('Class created.'); await this.load();
    });
  }
  viewPayment(item: any): void { this.notice.set(`Payment #${item.id}: ${item.status || 'status unavailable'}. Invoice details are available from /api/payments/${item.id}/invoice.`); }
  async createComplaint(): Promise<void> {
    await this.perform(async () => {
      await firstValueFrom(this.api.post('/api/v1/complaints', this.complaintForm));
      this.showComplaintForm.set(false); this.notice.set('Your support ticket has been submitted.'); await this.load();
    });
  }
  async assignComplaint(item: any): Promise<void> {
    await this.perform(async () => {
      await firstValueFrom(this.api.patch(`/api/v1/admin/complaints/${item.id}/assign`));
      this.notice.set('Ticket assigned to you.'); await this.load();
    });
  }
  async replyComplaint(item: any): Promise<void> {
    const content = window.prompt('Write your reply:');
    if (!content?.trim()) return;
    await this.perform(async () => {
      await firstValueFrom(this.api.post(`/api/v1/complaints/${item.id}/replies`, { content }));
      this.notice.set('Reply added.'); await this.load();
    });
  }
  async createPost(): Promise<void> {
    await this.perform(async () => {
      await firstValueFrom(this.api.post('/api/v1/forum/posts', this.postForm));
      this.showPostForm.set(false); this.notice.set('Your discussion is live.'); await this.load();
    });
  }
  async likePost(item: any): Promise<void> {
    await this.perform(async () => {
      await firstValueFrom(this.api.post(`/api/v1/forum/posts/${item.id}/like`, {}));
      await this.load();
    });
  }
  async loadComments(item: any): Promise<void> {
    try {
      const response = await firstValueFrom(this.api.get<any>(`/api/v1/forum/posts/${item.id}/comments`, { page: 0, size: 20 }));
      const comments = this.asArray(response);
      window.alert(comments.length ? comments.map(c => `${c.authorName || 'Member'}: ${c.content}`).join('\\n\\n') : 'No comments yet.');
    } catch { this.error.set('Could not load comments.'); }
  }
  viewExam(item: any): void {
    this.notice.set(`Exam ${item.titre || item.title || item.id} selected. Student attempt and answer submission endpoints are not currently exposed by the backend.`);
  }
  async saveProfile(): Promise<void> {
    await this.perform(async () => {
      const user = await firstValueFrom(this.api.put<UserProfile>('/api/v1/users/me', this.profileForm));
      this.auth.user.set(user); this.notice.set('Your profile has been updated.');
    });
  }
  async deleteAccount(): Promise<void> {
    if (!window.confirm('This will start deletion of your Skillora account and related data. Continue?')) return;
    await this.perform(async () => {
      await firstValueFrom(this.api.delete('/api/v1/users/me'));
      this.auth.logout();
    });
  }
  async decideRefund(item: any, approve: boolean): Promise<void> {
    let reason = '';
    if (!approve) {
      reason = window.prompt('Reason for rejection:') || '';
      if (!reason.trim()) return;
    }
    await this.perform(async () => {
      await firstValueFrom(this.api.post(`/api/refund-requests/${item.id}/${approve ? 'approve' : 'reject'}`, approve ? {} : { reason }));
      this.notice.set(`Refund request ${approve ? 'approved' : 'rejected'}.`); await this.load();
    });
  }
  private async perform(action: () => Promise<void>): Promise<void> {
    this.saving.set(true); this.error.set('');
    try { await action(); }
    catch (err: any) { this.error.set(err?.error?.message || err?.message || 'The operation failed.'); }
    finally { this.saving.set(false); }
  }
}
