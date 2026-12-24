import { Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { finalize } from 'rxjs';

import {
    LucideAngularModule,
    HandCoins,
    Plus,
    FileText,
    ClipboardList,
    ArrowRight,
    ArrowLeft,
    CircleCheck,
    Send,
    CalendarDays,
    Banknote,
    Check,
    Search,
    LockKeyhole,
    RefreshCw,
    Eye,
    X,
    Globe,
    MessageCircle
} from 'lucide-angular';

import {
    Credit,
    CreditRequest,
    CreditService
} from '../credit';

@Component({
    selector: 'app-credits',
    standalone: true,
    imports: [
        CommonModule,
        FormsModule,
        LucideAngularModule
    ],
    templateUrl: './credits.html',
    styleUrl: './credits.css'
})
export class CreditsComponent {

    private readonly creditService = inject(CreditService);

    readonly ico = {
        HandCoins,
        Plus,
        FileText,
        ClipboardList,
        ArrowRight,
        ArrowLeft,
        CircleCheck,
        Send,
        CalendarDays,
        Banknote,
        Check,
        Search,
        LockKeyhole,
        RefreshCw,
        Eye,
        X,
        Globe,
        MessageCircle
    };

    activeTab: 'depot' | 'historique' | 'conseiller' = 'depot';

    step: 'form' | 'confirmation' | 'success' = 'form';

    montant: number | null = null;
    dureeMois: number | null = null;

    createdCredit: Credit | null = null;

    submitting = false;
    error = '';

    credits: Credit[] = [];

    selectedCredit: Credit | null = null;

    loadingCredits = false;
    historyError = '';

    statusFilter = 'ALL';

    allCredits: Credit[] = [];

    advisorFilter = 'ALL';
    advisorSearch = '';

    loadingAdvisor = false;
    advisorError = '';
    advisorSuccess = '';

    decisionCredit: Credit | null = null;

    decisionStatus: 'ACCEPTEE' | 'REFUSEE' = 'ACCEPTEE';

    decisionReason = '';
    decisionError = '';

    processingDecision = false;

    get isValid(): boolean {
        return this.montant !== null
            && this.montant > 0
            && Number.isFinite(this.montant)
            && Number(this.montant.toFixed(2)) === this.montant
            && this.dureeMois !== null
            && Number.isInteger(this.dureeMois)
            && this.dureeMois > 0;
    }

    prepareConfirmation(): void {
        this.error = '';

        if (!this.isValid) {
            this.error = 'Veuillez vérifier le montant et la durée.';
            return;
        }

        this.step = 'confirmation';
    }

    goBack(): void {
        if (this.submitting) return;

        this.error = '';
        this.step = 'form';
    }

    submitCredit(): void {
        if (
            !this.isValid ||
            this.submitting ||
            this.step !== 'confirmation'
        ) {
            return;
        }

        const request: CreditRequest = {
            montant: this.montant!,
            dureeMois: this.dureeMois!
        };

        this.submitting = true;
        this.error = '';

        this.creditService.submitCredit(request)
            .pipe(
                finalize(() => this.submitting = false)
            )
            .subscribe({
                next: (credit) => {
                    this.createdCredit = credit;
                    this.step = 'success';
                },
                error: (err) => {
                    switch (err.status) {
                        case 400:
                            this.error = 'Les données saisies sont invalides.';
                            break;

                        case 401:
                            this.error = 'Veuillez vous connecter pour déposer une demande.';
                            break;

                        case 403:
                            this.error = 'Vous ne disposez pas des autorisations nécessaires.';
                            break;

                        default:
                            this.error = 'Impossible de confirmer le dépôt. Vérifiez vos demandes avant de réessayer.';
                    }
                }
            });
    }

    resetForm(): void {
        this.montant = null;
        this.dureeMois = null;
        this.createdCredit = null;
        this.error = '';
        this.step = 'form';
    }

    openHistory(): void {
        this.activeTab = 'historique';
        this.selectedCredit = null;
        this.statusFilter = 'ALL';
        this.loadCredits();
    }

    loadCredits(): void {
        if (this.loadingCredits) return;

        this.loadingCredits = true;
        this.historyError = '';
        this.selectedCredit = null;
        this.credits = [];

        this.creditService.getMyCredits()
            .pipe(
                finalize(() => this.loadingCredits = false)
            )
            .subscribe({
                next: (credits) => {
                    this.credits = credits;
                },
                error: (err) => {
                    switch (err.status) {
                        case 401:
                            this.historyError =
                                'Veuillez vous connecter pour consulter vos demandes.';
                            break;

                        case 403:
                            this.historyError =
                                'Vous ne disposez pas des autorisations nécessaires.';
                            break;

                        default:
                            this.historyError =
                                'Impossible de récupérer vos demandes.';
                    }
                }
            });
    }

    get filteredCredits(): Credit[] {
        if (this.statusFilter === 'ALL') {
            return this.credits;
        }

        return this.credits.filter(
            credit => credit.statut === this.statusFilter
        );
    }

    getStatusLabel(status: string): string {
        switch (status) {
            case 'EN_ATTENTE':
                return 'En attente';

            case 'ACCEPTEE':
                return 'Acceptée';

            case 'REFUSEE':
                return 'Refusée';

            default:
                return status;
        }
    }

    getStatusClass(status: string): string {
        switch (status) {
            case 'EN_ATTENTE':
                return 'pending';

            case 'ACCEPTEE':
                return 'accepted';

            case 'REFUSEE':
                return 'rejected';

            default:
                return '';
        }
    }

    openDetails(credit: Credit): void {
        this.selectedCredit = credit;
    }

    closeDetails(): void {
        this.selectedCredit = null;
    }

    openAdvisor(): void {
        this.activeTab = 'conseiller';
        this.advisorFilter = 'ALL';
        this.advisorSearch = '';
        this.advisorSuccess = '';
        this.loadAllCredits();
    }

    loadAllCredits(): void {
        if (this.loadingAdvisor) return;

        this.loadingAdvisor = true;
        this.advisorError = '';
        this.allCredits = [];

        this.creditService.getAllCredits()
            .pipe(
                finalize(() => this.loadingAdvisor = false)
            )
            .subscribe({
                next: (credits) => {
                    this.allCredits = credits;
                },
                error: (err) => {
                    switch (err.status) {
                        case 401:
                            this.advisorError =
                                'Veuillez vous connecter pour accéder à cet espace.';
                            break;

                        case 403:
                            this.advisorError =
                                'Cet espace est réservé aux conseillers.';
                            break;

                        default:
                            this.advisorError =
                                'Impossible de récupérer les demandes de crédit.';
                    }
                }
            });
    }

    get filteredAdvisorCredits(): Credit[] {
        const search = this.advisorSearch.trim().toLowerCase();

        return this.allCredits.filter(credit => {

            const matchesStatus =
                this.advisorFilter === 'ALL'
                || credit.statut === this.advisorFilter;

            const matchesSearch =
                credit.reference.toLowerCase().includes(search)
                || credit.client.toLowerCase().includes(search);

            return matchesStatus && matchesSearch;
        });
    }

    openDecision(
        credit: Credit,
        status: 'ACCEPTEE' | 'REFUSEE'
    ): void {

        if (credit.statut !== 'EN_ATTENTE') return;

        this.decisionCredit = credit;
        this.decisionStatus = status;
        this.decisionReason = '';
        this.decisionError = '';
        this.advisorSuccess = '';
    }

    closeDecision(): void {
        if (this.processingDecision) return;

        this.decisionCredit = null;
        this.decisionReason = '';
        this.decisionError = '';
    }

    confirmDecision(): void {
        if (
            !this.decisionCredit ||
            this.processingDecision ||
            this.decisionCredit.statut !== 'EN_ATTENTE'
        ) {
            return;
        }

        const motif = this.decisionReason.trim();

        if (!motif || motif.length > 1000) {
            this.decisionError =
                'Veuillez saisir un motif valide de 1 à 1000 caractères.';
            return;
        }

        const reference = this.decisionCredit.reference;

        this.processingDecision = true;
        this.decisionError = '';

        this.creditService.decideCredit(reference, {
            statut: this.decisionStatus,
            motif: motif
        })
            .pipe(
                finalize(() => this.processingDecision = false)
            )
            .subscribe({
                next: (updatedCredit) => {

                    this.allCredits = this.allCredits.map(credit =>
                        credit.reference === updatedCredit.reference
                            ? updatedCredit
                            : credit
                    );

                    this.advisorSuccess =
                        updatedCredit.statut === 'ACCEPTEE'
                            ? 'La demande a été acceptée avec succès.'
                            : 'La demande a été refusée avec succès.';

                    this.decisionCredit = null;
                    this.decisionReason = '';
                },

                error: (err) => {
                    switch (err.status) {

                        case 400:
                            this.decisionError =
                                'Le motif ou la décision est invalide.';
                            break;

                        case 401:
                            this.decisionError =
                                'Votre session a expiré.';
                            break;

                        case 403:
                            this.decisionError =
                                'Vous ne pouvez pas traiter cette demande.';
                            break;

                        case 409:
                            this.decisionCredit = null;
                            this.advisorSuccess = '';
                            this.loadAllCredits();
                            this.advisorError =
                                'Cette demande a déjà été traitée.';
                            break;

                        default:
                            this.decisionError =
                                'Impossible de confirmer la décision. Actualisez la liste.';
                    }
                }
            });
    }
}