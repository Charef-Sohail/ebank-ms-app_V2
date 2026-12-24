import {
    Component,
    Input,
    OnDestroy,
    inject
} from '@angular/core';

import { FormsModule } from '@angular/forms';
import { Subscription } from 'rxjs';

import {
    CreditDashboard,
    CreditService
} from '../credit';

@Component({
    selector: 'app-credit-dashboard',
    standalone: true,
    imports: [FormsModule],

    template: `

    <h3>Tableau de bord</h3>

    <p>
      Filtrer les indicateurs par date de dépôt · Web et Telegram
    </p>

    <!-- Filtre par période -->

    <div class="period">

      <label>
        Du
        <input
          type="date"
          [(ngModel)]="start"
          (change)="load()">
      </label>

      <label>
        Au
        <input
          type="date"
          [(ngModel)]="end"
          (change)="load()">
      </label>

      <button
        type="button"
        (click)="start = end = ''; load()">

        Toute la période

      </button>

    </div>

    <!-- Gestion des erreurs -->

    @if (error) {

      <p role="alert">{{ error }}</p>

    }

    @else if (stats; as s) {

      <!-- Indicateurs -->

      <div class="metrics">

        <div>
          En attente
          <b>{{ s.enAttente }}</b>
        </div>

        <div>
          Acceptées
          <b>{{ s.acceptees }}</b>
        </div>

        <div>
          Refusées
          <b>{{ s.refusees }}</b>
        </div>

        <div>
          Délai moyen
          <b>{{ duration(s.delaiMoyenSecondes) }}</b>
        </div>

      </div>

      <!-- Graphique de répartition -->

      @if (total > 0) {

        <div class="bar" aria-hidden="true">

          <i [style.width.%]="100 * s.enAttente / total"></i>

          <i [style.width.%]="100 * s.acceptees / total"></i>

          <i [style.width.%]="100 * s.refusees / total"></i>

        </div>

        <p>
          Total des demandes sur la période · {{ total }}
        </p>

      } @else {

        <p>Aucune demande sur cette période.</p>

      }

    } @else {

      <p role="status">
        Chargement des indicateurs…
      </p>

    }
  `,

    styles: [`

    :host {
      display: block;
      margin-bottom: 26px;
      color: #142544;
    }

    h3 {
      margin: 0 0 6px;
    }

    p, label {
      font-size: 13px;
      color: #52627a;
    }

    [role=alert] {
      color: #b42337;
    }

    /* Filtres */

    .period {
      display: flex;
      flex-wrap: wrap;
      gap: 12px;
      align-items: center;
      margin: 18px 0;
    }

    input, button {
      font: inherit;
      padding: 9px;
      border: 1px solid #dce3ee;
      border-radius: 9px;
      background: white;
    }

    button {
      color: #2848cc;
      cursor: pointer;
      font-size: 13px;
    }

    /* Cartes statistiques */

    .metrics {
      display: grid;
      grid-template-columns:
        repeat(auto-fit, minmax(150px, 1fr));
      gap: 12px;
    }

    .metrics div {
      padding: 16px;
      background: #f7f9ff;
      border-radius: 12px;
      font-size: 13px;
    }

    b {
      display: block;
      font-size: 22px;
      margin-top: 8px;
      color: #3155ff;
    }

    .metrics div:first-child b {
      color: #a65c00;
    }

    .metrics div:nth-child(2) b {
      color: #15803d;
    }

    .metrics div:nth-child(3) b {
      color: #be123c;
    }

    /* Graphique */

    .bar {
      display: flex;
      height: 9px;
      border-radius: 9px;
      overflow: hidden;
      margin: 18px 0 8px;
    }

    i:first-child {
      background: #e99b19;
    }

    i:nth-child(2) {
      background: #16a34a;
    }

    i:last-child {
      background: #e44861;
    }

  `]
})
export class CreditDashboardComponent implements OnDestroy {

    private api = inject(CreditService);

    private request?: Subscription;

    start = '';
    end = '';

    error = '';

    stats?: CreditDashboard;

    total = 0;

    // Actualisation demandée par le composant parent
    @Input()
    set refresh(value: number) {
        this.load();
    }

    // Chargement des statistiques
    load(): void {

        this.request?.unsubscribe();

        this.stats = undefined;
        this.error = '';

        // Validation de la période
        if (this.start && this.end && this.start > this.end) {

            this.error =
                'La date de début dépasse la date de fin.';

            return;
        }

        this.request = this.api
            .getDashboard(this.start, this.end)
            .subscribe({

                next: s => {

                    this.stats = s;

                    this.total =
                        s.enAttente +
                        s.acceptees +
                        s.refusees;
                },

                error: e => {

                    this.error = e.status === 403

                        ? 'Accès réservé aux conseillers.'

                        : e.status === 401

                            ? 'Connectez-vous pour voir les indicateurs.'

                            : 'Indicateurs indisponibles. Cliquez sur Actualiser.';
                }
            });
    }

    // Conversion du délai moyen
    duration(seconds: number | null): string {

        if (seconds === null) {
            return '—';
        }

        if (seconds < 60) {
            return Math.floor(seconds) + ' s';
        }

        const minutes = Math.floor(seconds / 60);

        return minutes < 60

            ? minutes + ' min'

            : Math.floor(minutes / 60)
            + ' h '
            + minutes % 60
            + ' min';
    }

    ngOnDestroy(): void {
        this.request?.unsubscribe();
    }
}