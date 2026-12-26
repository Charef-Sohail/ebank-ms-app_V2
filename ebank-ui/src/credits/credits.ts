import { Component, inject, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { finalize } from 'rxjs';
import { CreditDashboardComponent } from './credit-dashboard';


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
    MessageCircle,
    Copy,
    Clock,
    Link2,
    ShieldCheck
} from 'lucide-angular';

import {
    Credit,
    CreditRequest,
    CreditService
} from '../credit';
import { auth } from '../auth';

@Component({
    selector: 'app-credits',
    standalone: true,
    imports: [
        CommonModule,
        FormsModule,
        LucideAngularModule,
        CreditDashboardComponent
    ],
    templateUrl: './credits.html',
    styleUrl: './credits.css'
})
export class CreditsComponent implements OnDestroy {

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
        MessageCircle,
        Copy,
        Clock,
        Link2,
        ShieldCheck
    };

    telegramCode = '';
    telegramExpiration = 0;
    remainingSeconds = 0;

    generatingCode = false;
    telegramError = '';
    copied = false;

    private countdownTimer?: ReturnType<typeof setInterval>;
    private copyTimer?: ReturnType<typeof setTimeout>;

    readonly auth = auth;

    activeTab: 'depot' | 'historique' | 'conseiller' | 'telegram' = 'depot';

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

    dashboardVersion = 0;

    constructor() {
        if (auth.isAdvisor) this.openAdvisor();
    }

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
        if (!auth.isClient) return;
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
        if (!auth.isAdvisor) return;
        this.activeTab = 'conseiller';
        this.advisorFilter = 'ALL';
        this.advisorSearch = '';
        this.advisorSuccess = '';
        this.loadAllCredits();
    }

    loadAllCredits(): void {
        if (this.loadingAdvisor) return;

        this.dashboardVersion++;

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
                    this.dashboardVersion++;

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

    generateTelegramCode(): void {

        if (this.generatingCode) return;

        this.generatingCode = true;
        this.telegramError = '';
        this.copied = false;

        this.stopCountdown();

        this.telegramCode = '';
        this.remainingSeconds = 0;

        this.creditService.generateTelegramCode()
            .pipe(
                finalize(() => this.generatingCode = false)
            )
            .subscribe({

                next: (response) => {

                    this.telegramCode = response.code;

                    this.telegramExpiration =
                        new Date(response.expiration).getTime();

                    this.startCountdown();
                },

                error: (err) => {

                    switch (err.status) {

                        case 401:
                            this.telegramError =
                                'Veuillez vous connecter pour associer votre compte Telegram.';
                            break;

                        case 403:
                            this.telegramError =
                                'Cette fonctionnalité est réservée aux clients.';
                            break;

                        default:
                            this.telegramError =
                                'Impossible de générer le code Telegram.';
                    }
                }
            });
    }

    startCountdown(): void {

        this.stopCountdown();

        this.updateCountdown();

        if (this.remainingSeconds > 0) {

            this.countdownTimer = setInterval(() => {
                this.updateCountdown();
            }, 1000);

        }
    }

    updateCountdown(): void {

        const difference = this.telegramExpiration - Date.now();

        this.remainingSeconds = Math.max(
            0,
            Math.ceil(difference / 1000)
        );

        if (this.remainingSeconds <= 0) {

            this.stopCountdown();

            this.telegramCode = '';
            this.copied = false;
        }
    }

    stopCountdown(): void {

        if (this.countdownTimer !== undefined) {

            clearInterval(this.countdownTimer);

            this.countdownTimer = undefined;
        }
    }

    get formattedTime(): string {

        const minutes = Math.floor(this.remainingSeconds / 60);

        const seconds = this.remainingSeconds % 60;

        return `${minutes.toString().padStart(2, '0')}:${seconds
            .toString()
            .padStart(2, '0')}`;
    }

    get telegramCommand(): string {
        return `/link ${this.telegramCode}`;
    }

    async copyTelegramCommand(): Promise<void> {

        this.updateCountdown();

        if (!this.telegramCode) return;

        this.telegramError = '';

        try {

            await navigator.clipboard.writeText(
                this.telegramCommand
            );

            this.copied = true;

            clearTimeout(this.copyTimer);

            this.copyTimer = setTimeout(() => {
                this.copied = false;
            }, 3000);

        } catch {

            this.telegramError =
                'Copiez manuellement la commande affichée.';
        }
    }

    ngOnDestroy(): void {

        this.stopCountdown();

        clearTimeout(this.copyTimer);
    }


}