import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AuthService } from '../auth/auth.service';
import { ToastService } from '../services/toast.service';

let handlingExpiry = false;

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const toast = inject(ToastService);
  const token = auth.skilloraToken();

  const isKeycloakRequest = req.url.startsWith(environment.keycloak.url);
  const isExchange = req.url.includes('/api/v1/auth/exchange');
  const isPublicAuth =
    req.url.includes('/api/v1/auth/register') ||
    req.url.includes('/api/v1/auth/login');

  const request =
    !token || isKeycloakRequest || isExchange || isPublicAuth
      ? req
      : req.clone({ setHeaders: { Authorization: `Bearer ${token}` } });

  return next(request).pipe(
    catchError((error: unknown) => {
      if (
        error instanceof HttpErrorResponse &&
        error.status === 401 &&
        !isKeycloakRequest &&
        !isExchange &&
        !isPublicAuth &&
        auth.skilloraToken() &&
        !handlingExpiry
      ) {
        handlingExpiry = true;
        auth.clearSession();
        toast.error('Your session has expired. Please sign in again.');
        void router.navigate(['/login']).finally(() => {
          handlingExpiry = false;
        });
      }
      return throwError(() => error);
    })
  );
};
