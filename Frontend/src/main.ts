import { bootstrapApplication } from '@angular/platform-browser';
import { importProvidersFrom, inject, provideAppInitializer } from '@angular/core';
import { provideRouter } from '@angular/router';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import {
  LucideAngularModule,
  LayoutDashboard,
  BookOpen,
  GraduationCap,
  Users,
  Wallet,
  RotateCcw,
  FileText,
  MessageSquare,
  LifeBuoy,
  User,
  LogOut,
  Layers,
  Shield
} from 'lucide-angular';
import { AppComponent } from './app/app.component';
import { routes } from './app/app.routes';
import { AuthService } from './app/core/auth/auth.service';
import { authInterceptor } from './app/core/interceptors/auth.interceptor';

bootstrapApplication(AppComponent, {
  providers: [
    provideRouter(routes),
    provideHttpClient(withInterceptors([authInterceptor])),
    importProvidersFrom(
      LucideAngularModule.pick({
        LayoutDashboard,
        BookOpen,
        GraduationCap,
        Users,
        Wallet,
        RotateCcw,
        FileText,
        MessageSquare,
        LifeBuoy,
        User,
        LogOut,
        Layers,
        Shield
      })
    ),
    provideAppInitializer(() => inject(AuthService).initialize())
  ]
}).catch(err => console.error(err));
