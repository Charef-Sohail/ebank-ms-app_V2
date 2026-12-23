import { inject, Injectable, signal } from '@angular/core';
import { HttpClient, HttpInterceptorFn } from '@angular/common/http';
import { finalize, forkJoin, retry, timer, throwError } from 'rxjs';

export type AccountType = 'CURRENT_ACCOUNT' | 'SAVING_ACCOUNT';
export interface Customer {
  id: number;
  name: string;
  email: string;
}
export interface Account {
  id: string;
  customerId: number;
  balance: number;
  type: AccountType;
  createdAt: string;
  customer?: Customer;
}
export const busy = signal(0);
export const loading: HttpInterceptorFn = (request, next) => {
  busy.update((n) => n + 1);
  return next(request).pipe(finalize(() => busy.update((n) => n - 1)));
};

@Injectable({ providedIn: 'root' })
export class Bank {
  private http = inject(HttpClient);
  private customers = '/CUSTOMER-SERVICE/customers';
  private accounts = '/EBANK-SERVICE/accounts';
  snapshot() {
    return forkJoin({
      clients: this.http.get<Customer[]>(this.customers),
      accounts: this.http.get<Account[]>(this.accounts),
    }).pipe(
      retry({
        count: 5,
        delay: (err) => ([0, 404, 502, 503].includes(err.status) ? timer(1600) : throwError(() => err)),
      }),
    );
  }
  details(id: string) {
    return this.http.get<Account>(this.accounts + '/' + encodeURIComponent(id));
  }
  createCustomer(data: Omit<Customer, 'id'>) {
    return this.http.post<Customer>(this.customers, data);
  }
  createAccount(data: Pick<Account, 'customerId' | 'type' | 'balance'>) {
    return this.http.post<Account>(this.accounts, data);
  }
  mode() {
    return this.http.get('/EBANK-BOT/mode', { responseType: 'text' });
  }
  stream(query: string, conversationId: string) {
    return this.http.get('/EBANK-BOT/chatStream', {
      params: { query, conversationId },
      responseType: 'text',
      observe: 'events',
      reportProgress: true,
    });
  }
}
