import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';

export interface CreditNotice {
  eventId: string;
  reference: string;
  statut: 'ACCEPTEE' | 'REFUSEE';
  message: string;
  motif: string;
  decisionDate: string;
  lue: boolean;
}

@Injectable({ providedIn: 'root' })
export class NotificationService {
  private readonly http = inject(HttpClient);
  private readonly url = '/NOTIFICATION-SERVICE/notifications/moi';

  unread() {
    return this.http.get<{ count: number }>(this.url + '/non-lues');
  }

  list() {
    return this.http.get<CreditNotice[]>(this.url);
  }

  markRead(eventId: string) {
    return this.http.patch<CreditNotice>(
      this.url + '/' + encodeURIComponent(eventId) + '/lue', {}
    );
  }
}
