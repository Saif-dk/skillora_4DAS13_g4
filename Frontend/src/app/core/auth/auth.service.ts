import { Injectable, signal, computed } from '@angular/core';
import Keycloak from 'keycloak-js';
import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';import { firstValueFrom } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AuthResponse, UserProfile, UserRole } from '../models/models';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly keycloak = new Keycloak({
    url: environment.keycloak.url,
    realm: environment.keycloak.realm,
    clientId: environment.keycloak.clientId
  });

  readonly user = signal<UserProfile | null>(null);
  readonly skilloraToken = signal<string | null>(sessionStorage.getItem('skillora_token'));
  readonly isAuthenticated = computed(() => !!this.skilloraToken() && !!this.user());
  readonly role = computed<UserRole | null>(() => this.user()?.role ?? null);
  private initialized = false;

  constructor(private http: HttpClient) {}

  async initialize(): Promise<void> {
    if (this.initialized) return;
    this.initialized = true;

    const saved = this.skilloraToken();
    if (saved) {
      try {
        const profile = await firstValueFrom(this.http.get<UserProfile>(`${environment.apiUrl}/api/v1/users/me`));
        this.user.set(profile);
        return;
      } catch {
        this.clearSession();
      }
    }

    try {
      const authenticated = await this.keycloak.init({
         pkceMethod: 'S256',
         checkLoginIframe: false
       });
      if (authenticated && this.keycloak.token) {
        await this.exchangeToken(this.keycloak.token);
      }
    } catch (error) {
      console.error('Keycloak initialization failed. Check the frontend client configuration.', error);
    }
  }

  async login(): Promise<void> {
    await this.keycloak.login({ redirectUri: `${window.location.origin}/auth/callback` });
  }

  async register(): Promise<void> {
    await this.keycloak.register({ redirectUri: `${window.location.origin}/auth/callback` });
  }

  async completeLogin(): Promise<void> {
    if (this.keycloak.authenticated && this.keycloak.token) {
      await this.exchangeToken(this.keycloak.token);
    } else if (!this.skilloraToken()) {
      await this.login();
    }
  }
async loginWithCredentials(email: string, password: string): Promise<void> {
  const url =
    `${environment.keycloak.url}/realms/${environment.keycloak.realm}/protocol/openid-connect/token`;

  const body = new HttpParams()
    .set('grant_type', 'password')
    .set('client_id', environment.keycloak.clientId)
    .set('username', email)
    .set('password', password);

  const response = await firstValueFrom(
    this.http.post<{ access_token: string }>(url, body, {
      headers: {
        'Content-Type': 'application/x-www-form-urlencoded'
      }
    })
  );

  await this.exchangeToken(response.access_token);
}
  private async exchangeToken(keycloakToken: string): Promise<void> {
    const headers = new HttpHeaders({ Authorization: `Bearer ${keycloakToken}` });
    const response = await firstValueFrom(
      this.http.post<AuthResponse>(`${environment.apiUrl}/api/v1/auth/exchange`, {}, { headers })
    );
    this.setSession(response);
  }

  setSession(response: AuthResponse): void {
    this.skilloraToken.set(response.token);
    sessionStorage.setItem('skillora_token', response.token);
    this.user.set(response.user);
  }

  async refreshProfile(): Promise<void> {
    const profile = await firstValueFrom(
      this.http.get<UserProfile>(`${environment.apiUrl}/api/v1/users/me`)
    );
    this.user.set(profile);
  }

  logout(): void {
    this.clearSession();
    void this.keycloak.logout({ redirectUri: window.location.origin });
  }

  clearSession(): void {
    this.skilloraToken.set(null);
    this.user.set(null);
    sessionStorage.removeItem('skillora_token');
  }

  hasRole(...roles: UserRole[]): boolean {
    return !!this.user() && roles.includes(this.user()!.role);
  }
}
