import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import Keycloak from 'keycloak-js';
import { catchError, from, switchMap, throwError } from 'rxjs';

// Configuration publique : aucun secret ici.
const keycloak = new Keycloak({ url: 'http://localhost:8080', realm: 'ebank', clientId: 'ebank-ui' });
const protectedPrefixes = [
  '/CREDIT-SERVICE/', '/NOTIFICATION-SERVICE/', '/CUSTOMER-SERVICE/', '/EBANK-SERVICE/', '/EBANK-BOT/',
];
const home = () => location.origin + '/';

export const auth = {
  get loggedIn() { return !!keycloak.authenticated; },
  get name(): string {
    const t = keycloak.tokenParsed;
    return t?.['name'] ?? t?.['preferred_username'] ?? '';
  },
  get isClient() { return keycloak.hasRealmRole('CLIENT'); },
  get isAdvisor() { return keycloak.hasRealmRole('CONSEILLER'); },
  login() {
    sessionStorage.setItem('ebank-page', location.hash);
    return keycloak.login({ redirectUri: home() });
  },
  logout() { return keycloak.logout({ redirectUri: home() }); },
};

export async function initAuth() {
  try {
    await keycloak.init({ pkceMethod: 'S256', responseMode: 'query', checkLoginIframe: false });
  } catch (e) {
    console.error('Keycloak indisponible', e);
  }
  const page = sessionStorage.getItem('ebank-page');
  if (page) {
    sessionStorage.removeItem('ebank-page');
    location.hash = page;
  }
}

export const bearer: HttpInterceptorFn = (request, next) => {
  if (!auth.loggedIn || !protectedPrefixes.some((p) => request.url.startsWith(p))) return next(request);
  return from(keycloak.updateToken(30)).pipe(
    catchError((e) => {
      auth.login();
      return throwError(() => e);
    }),
    switchMap(() => next(request.clone({ setHeaders: { Authorization: `Bearer ${keycloak.token}` } }))),
    catchError((e) => {
      // Une seule reprise de session par minute, pour éviter une boucle sur 401.
      if (e instanceof HttpErrorResponse && e.status === 401) {
        const last = Number(sessionStorage.getItem('ebank-401') ?? 0);
        if (Date.now() - last > 60000) {
          sessionStorage.setItem('ebank-401', String(Date.now()));
          auth.login();
        }
      }
      return throwError(() => e);
    }),
  );
};
