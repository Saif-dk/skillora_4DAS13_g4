import { Routes } from '@angular/router';
import { authGuard, roleGuard } from './core/guards/auth.guard';
import { LandingComponent } from './features/landing/landing.component';
import { CallbackComponent } from './features/auth/callback.component';
import { ShellComponent } from './layouts/shell/shell.component';
import { WorkspaceComponent } from './features/workspace/workspace.component';
import { RegisterComponent } from './features/auth/register.component';
import { LoginComponent } from './features/auth/login.component';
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
      { path: ':section', component: WorkspaceComponent }
    ]
  },
  { path: '**', redirectTo: '' }
];
