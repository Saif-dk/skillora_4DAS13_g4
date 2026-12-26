import { Routes } from '@angular/router';
import { authGuard, roleGuard } from './core/guards/auth.guard';
import { LandingComponent } from './features/landing/landing.component';
import { CallbackComponent } from './features/auth/callback.component';
import { RegisterComponent } from './features/auth/register.component';
import { LoginComponent } from './features/auth/login.component';
import { ShellComponent } from './layouts/shell/shell.component';
import { DashboardComponent } from './features/dashboard/dashboard.component';
import { CoursesListComponent } from './features/courses/courses-list.component';
import { CourseDetailComponent } from './features/courses/course-detail.component';
import { ClassesListComponent } from './features/classes/classes-list.component';
import { ClassDetailComponent } from './features/classes/class-detail.component';
import { PaymentsComponent } from './features/payments/payments.component';
import { PaymentDetailComponent } from './features/payments/payment-detail.component';
import { RefundsComponent } from './features/payments/refunds.component';
import { ExamsListComponent } from './features/exams/exams-list.component';
import { ExamDetailComponent } from './features/exams/exam-detail.component';
import { ForumListComponent } from './features/forum/forum-list.component';
import { ForumDetailComponent } from './features/forum/forum-detail.component';
import { ComplaintsListComponent } from './features/complaints/complaints-list.component';
import { ComplaintDetailComponent } from './features/complaints/complaint-detail.component';
import { UsersAdminComponent } from './features/users/users-admin.component';
import { ProfileComponent } from './features/profile/profile.component';

export const routes: Routes = [
  { path: '', component: LandingComponent },
  { path: 'register', component: RegisterComponent },
  { path: 'login', component: LoginComponent },
  { path: 'auth/callback', component: CallbackComponent },
  {
    path: 'app',
    component: ShellComponent,
    canActivate: [authGuard],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
      { path: 'dashboard', component: DashboardComponent },
      { path: 'courses', component: CoursesListComponent },
      { path: 'courses/:id', component: CourseDetailComponent },
      { path: 'classes', component: ClassesListComponent, data: { mode: 'classes' } },
      { path: 'classes/:id', component: ClassDetailComponent },
      {
        path: 'learning',
        component: ClassesListComponent,
        data: { mode: 'learning' },
        canActivate: [roleGuard(['STUDENT'])]
      },
      {
        path: 'payments',
        component: PaymentsComponent,
        canActivate: [roleGuard(['STUDENT', 'ADMIN'])]
      },
      {
        path: 'payments/:id',
        component: PaymentDetailComponent,
        canActivate: [roleGuard(['STUDENT', 'ADMIN'])]
      },
      {
        path: 'refunds',
        component: RefundsComponent,
        canActivate: [roleGuard(['ADMIN'])]
      },
      { path: 'exams', component: ExamsListComponent },
      { path: 'exams/:id', component: ExamDetailComponent },
      { path: 'forum', component: ForumListComponent },
      { path: 'forum/:id', component: ForumDetailComponent },
      { path: 'complaints', component: ComplaintsListComponent },
      { path: 'complaints/:id', component: ComplaintDetailComponent },
      {
        path: 'users',
        component: UsersAdminComponent,
        canActivate: [roleGuard(['ADMIN'])]
      },
      { path: 'profile', component: ProfileComponent },
      { path: '**', redirectTo: 'dashboard' }
    ]
  },
  { path: '**', redirectTo: '' }
];
