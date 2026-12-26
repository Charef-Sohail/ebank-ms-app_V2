import { Component, HostListener, inject, ElementRef, ViewChild } from '@angular/core';
import { CommonModule } from '@angular/common';
import { HttpEventType } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Observable, finalize } from 'rxjs';
import { CreditsComponent } from './credits/credits';
import { NotificationBell } from './notifications/notification-bell';
import {
  LucideAngularModule,
  LayoutDashboard,
  Users,
  Wallet,
  HandCoins,
  MessagesSquare,
  RefreshCw,
  Plus,
  ArrowRight,
  ChevronRight,
  Eye,
  EyeOff,
  Search,
  X,
  Send,
  Landmark,
  ChevronLeft,
  Sparkles,
  RotateCcw,
  Clock,
  CircleX,
  Globe,
  MessageCircle
} from 'lucide-angular';
import { Bank, Customer, Account, AccountType, busy } from './bank';
import { auth } from './auth';

@Component({
  selector: 'ebank-root',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    LucideAngularModule,
    CreditsComponent,
    NotificationBell
  ],
  templateUrl: './app.html',
})
export class App {
  readonly ico = {
    LayoutDashboard,
    Users,
    Wallet,
    MessagesSquare,
    RefreshCw,
    Plus,
    ArrowRight,
    ChevronRight,
    Eye,
    EyeOff,
    Search,
    X,
    Send,
    Landmark,
    ChevronLeft,
    Sparkles,
    RotateCcw,
    HandCoins,
    Clock,
    CircleX,
    Globe,
    MessageCircle
  };
  readonly nav = [
    { id: 'accueil', name: 'Vue d’ensemble', icon: LayoutDashboard },
    { id: 'clients', name: 'Clients', icon: Users },
    { id: 'comptes', name: 'Comptes', icon: Wallet },
    { id: 'credits', name: 'Crédits', icon: HandCoins },
    { id: 'assistant', name: 'Assistant', icon: MessagesSquare },
  ];
  readonly bank = inject(Bank);
  readonly busy = busy;
  readonly auth = auth;
  readonly types: Record<AccountType, string> = {
    CURRENT_ACCOUNT: 'Courant',
    SAVING_ACCOUNT: 'Épargne',
  };
  readonly menu = this.nav.filter((n) => auth.isAdvisor || n.id === 'credits');
  page = this.menu[0];
  clients: Customer[] = [];
  accounts: Account[] = [];
  search = '';
  filter = '';
  pageNo = 0;
  hidden = false;
  loaded = false;
  error = '';
  notice = '';
  saving = false;
  @ViewChild('dialog') dialog!: ElementRef<HTMLDialogElement>;
  modal = '';
  detail?: Account;
  owner?: Customer;
  detailError = '';
  formError = '';
  name = '';
  email = '';
  balance: number | null = 0;
  accountType: AccountType = 'CURRENT_ACCOUNT';
  clientId: number | null = null;
  mode = '';
  query = '';
  asking = false;
  conversation = crypto.randomUUID();
  messages: { mine: boolean; text: string }[] = [];
  readonly suggestions = ['Liste les clients', 'Liste les comptes', 'Solde total'];

  constructor() {
    this.navigate();
    this.refresh();
  }
  @HostListener('window:hashchange')
  navigate() {
    this.page = this.menu.find((n) => n.id === location.hash.slice(1)) ?? this.menu[0];
    this.search = '';
    this.filter = '';
    this.pageNo = 0;
    this.notice = '';
    if (this.dialog?.nativeElement.open) this.dialog.nativeElement.close();
  }
  refresh() {
    if (!auth.isAdvisor) return;
    this.error = '';
    this.notice = '';
    this.bank.snapshot().subscribe({
      next: ({ clients, accounts }) => {
        this.clients = clients;
        this.accounts = accounts.sort((a, b) => b.createdAt.localeCompare(a.createdAt));
        this.loaded = true;
        this.pageNo = 0;
      },
      error: () =>
        (this.error =
          'Connexion impossible. Vérifie Eureka, la Gateway et les services clients et comptes, puis actualise.'),
    });
    this.bank.mode().subscribe({ next: (v) => (this.mode = v), error: () => (this.mode = '') });
  }
  get total() {
    return this.accounts.reduce((sum, a) => sum + a.balance, 0);
  }
  get currents() {
    return this.accounts.filter((a) => a.type === 'CURRENT_ACCOUNT').length;
  }
  get share() {
    return this.accounts.length ? (100 * this.currents) / this.accounts.length : 0;
  }
  customer(id: number) {
    return this.clients.find((c) => c.id === id);
  }
  owned(id: number) {
    return this.accounts.filter((a) => a.customerId === id);
  }
  match(s: string) {
    return s.toLowerCase().includes(this.search.trim().toLowerCase());
  }
  get customers() {
    return this.clients.filter((c) => this.match(c.name + ' ' + c.email + ' ' + c.id));
  }
  get filtered() {
    return this.accounts.filter(
      (a) =>
        (!this.filter || this.filter === a.type) &&
        this.match(a.id + ' ' + this.customer(a.customerId)?.name + ' ' + a.customerId),
    );
  }
  get lastPage() {
    return Math.max(
      0,
      Math.ceil((this.page.id === 'clients' ? this.customers.length : this.filtered.length) / 8) - 1,
    );
  }
  get visible() {
    return this.page.id === 'accueil'
      ? this.accounts.slice(0, 5)
      : this.filtered.slice(this.pageNo * 8, this.pageNo * 8 + 8);
  }
  open(kind: string, id?: number) {
    this.modal = kind;
    this.formError = '';
    this.detailError = '';
    this.notice = '';
    this.detail = undefined;
    this.owner = id ? this.customer(id) : undefined;
    this.name = '';
    this.email = '';
    this.clientId = id ?? null;
    this.balance = 0;
    this.accountType = 'CURRENT_ACCOUNT';
    if (!this.dialog.nativeElement.open) this.dialog.nativeElement.showModal();
  }
  inspect(a: Account) {
    this.open('Détail du compte', a.customerId);
    this.detail = a;
    this.bank.details(a.id).subscribe({
      next: (data) => {
        if (this.detail?.id === a.id) this.detail = data;
      },
      error: () => {
        if (this.detail?.id === a.id) this.detailError = 'Impossible de vérifier le titulaire.';
      },
    });
  }
  save() {
    if (this.saving) return;
    const client = this.modal === 'Nouveau client';
    const result: Observable<Customer | Account> = client
      ? this.bank.createCustomer({ name: this.name.trim(), email: this.email.trim() })
      : this.bank.createAccount({
          customerId: this.clientId!,
          type: this.accountType,
          balance: this.balance!,
        });
    this.saving = true;
    this.formError = '';
    result.pipe(finalize(() => (this.saving = false))).subscribe({
      next: () => {
        this.dialog.nativeElement.close();
        this.search = '';
        this.filter = '';
        this.refresh();
        this.notice = client ? 'Client ajouté.' : 'Compte ouvert.';
      },
      error: (e) =>
        (this.formError =
          e.status === 400
            ? 'Vérifie les champs du formulaire.'
            : e.status === 404
              ? 'Client introuvable.'
              : 'Enregistrement impossible. Vérifie les services.'),
    });
  }
  reset() {
    this.messages = [];
    this.conversation = crypto.randomUUID();
  }
  ask(q: string) {
    if (this.asking || !q.trim()) return;
    const reply = { mine: false, text: '' };
    this.messages.push({ mine: true, text: q.trim() }, reply);
    this.asking = true;
    this.query = '';
    this.scroll();
    this.bank
      .stream(q.trim(), this.conversation)
      .pipe(
        finalize(() => {
          this.asking = false;
          this.scroll();
        }),
      )
      .subscribe({
        next: (e) => {
          if (e.type === HttpEventType.DownloadProgress) reply.text = e.partialText || '';
          if (e.type === HttpEventType.Response) reply.text = e.body || 'Réponse vide.';
          this.scroll();
        },
        error: () =>
          (reply.text =
            'Réponse indisponible. Vérifie le bot, ses connexions MCP et la configuration du modèle.'),
      });
  }
  scroll() {
    setTimeout(() => {
      const el = document.querySelector('.messages');
      if (el) el.scrollTop = el.scrollHeight;
    });
  }
}