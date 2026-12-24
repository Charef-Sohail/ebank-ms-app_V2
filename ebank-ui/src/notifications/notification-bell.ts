import { Component, inject, OnDestroy, OnInit } from '@angular/core';
import { DatePipe } from '@angular/common';
import { Bell, X, RefreshCw, Check, LucideAngularModule } from 'lucide-angular';
import { Subscription, timer, timeout } from 'rxjs';
import { CreditNotice, NotificationService } from './notification.service';

@Component({
  selector: 'app-notification-bell',
  standalone: true,
  imports: [DatePipe, LucideAngularModule],
  templateUrl: './notification-bell.html',
  styleUrl: './notification-bell.css'
})
export class NotificationBell implements OnInit, OnDestroy {
  readonly icons = { Bell, X, RefreshCw, Check };
  private readonly api = inject(NotificationService);
  private readonly subscriptions = new Subscription();
  private paused = false;
  private counting?: Subscription;
  count = 0;
  items: CreditNotice[] = [];
  error = '';
  loading = false;
  saving = '';
  visible = false;

  ngOnInit() {
    this.subscriptions.add(timer(0, 30000).subscribe(() => {
      if (this.visible || this.paused || document.hidden || this.saving || this.loading) return;
      this.counting = this.api.unread().pipe(timeout(10000)).subscribe({
        next: result => this.count = result.count,
        error: e => {
          this.count = 0;
          this.paused = e.status === 401 || e.status === 403;
        }
      });
    }));
  }

  open(panel: HTMLDialogElement) {
    this.visible = true;
    panel.showModal();
    this.reload();
  }

  close() {
    this.visible = false;
    this.items = [];
  }

  reload() {
    if (this.loading || this.saving) return;
    this.counting?.unsubscribe();
    this.loading = true;
    this.error = '';
    this.items = [];
    this.subscriptions.add(this.api.list().pipe(timeout(12000)).subscribe({
      next: list => {
        this.loading = false;
        this.paused = false;
        this.count = list.filter(n => !n.lue).length;
        if (this.visible) this.items = list;
      },
      error: e => this.fail(e.status)
    }));
  }

  read(item: CreditNotice) {
    if (item.lue || this.saving) return;
    this.saving = item.eventId;
    this.error = '';
    this.subscriptions.add(this.api.markRead(item.eventId).pipe(timeout(12000)).subscribe({
      next: saved => {
        this.saving = '';
        if (!this.visible || !this.items.length) {
          if (this.visible) this.reload();
          else this.count = Math.max(0, this.count - 1);
          return;
        }
        this.items = this.items.map(n => n.eventId === saved.eventId ? saved : n);
        this.count = this.items.filter(n => !n.lue).length;
      },
      error: e => this.fail(e.status)
    }));
  }

  private fail(status: number) {
    this.loading = false;
    this.saving = '';
    this.paused = status === 401 || status === 403;
    if (this.paused) {
      this.count = 0;
      this.items = [];
    }
    this.error = status === 401 ? 'Connectez-vous pour consulter vos notifications.'
      : status === 403 ? 'Cet espace est réservé aux clients.'
      : 'Notifications indisponibles. Actualisez pour réessayer.';
  }

  ngOnDestroy() {
    this.counting?.unsubscribe();
    this.subscriptions.unsubscribe();
  }
}
