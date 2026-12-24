import { inject, Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

export type CreditStatus =
    | 'EN_ATTENTE'
    | 'ACCEPTEE'
    | 'REFUSEE';

export type CreditChannel = 'ANGULAR' | 'TELEGRAM';

export interface Credit {
    reference: string;
    client: string;
    montant: number;
    dureeMois: number;
    canal: CreditChannel;
    statut: CreditStatus;
    deposeLe: string;
    traiteLe: string | null;
    motif: string | null;
}

export interface CreditRequest {
    montant: number;
    dureeMois: number;
}

export interface CreditDecision {
    statut: 'ACCEPTEE' | 'REFUSEE';
    motif: string;
}

export interface CreditDashboard {
    enAttente: number;
    acceptees: number;
    refusees: number;
    delaiMoyenSecondes: number | null;
}

export interface TelegramLinkCode {
    code: string;
    expiration: string;
}

@Injectable({
    providedIn: 'root'
})
export class CreditService {

    private readonly http = inject(HttpClient);

    private readonly apiUrl = '/CREDIT-SERVICE/credits';

    generateTelegramCode(): Observable<TelegramLinkCode> {
        return this.http.post<TelegramLinkCode>(
            `${this.apiUrl}/moi/telegram/code`,
            {}
        );
    }

    // Déposer une demande
    submitCredit(request: CreditRequest): Observable<Credit> {
        return this.http.post<Credit>(
            this.apiUrl,
            request
        );
    }

    // Consulter mes demandes
    getMyCredits(): Observable<Credit[]> {
        return this.http.get<Credit[]>(
            `${this.apiUrl}/moi`
        );
    }

    // Consulter une demande par référence
    getMyCredit(reference: string): Observable<Credit> {
        return this.http.get<Credit>(
            `${this.apiUrl}/moi/${reference}`
        );
    }

    // Consulter toutes les demandes (conseiller)
    getAllCredits(): Observable<Credit[]> {
        return this.http.get<Credit[]>(
            `${this.apiUrl}/conseiller`
        );
    }

    // Accepter ou refuser une demande
    decideCredit(
        reference: string,
        decision: CreditDecision
    ): Observable<Credit> {
        return this.http.post<Credit>(
            `${this.apiUrl}/conseiller/${reference}/decision`,
            decision
        );
    }

    // Récupérer les statistiques
    getDashboard(
        debut?: string,
        fin?: string
    ): Observable<CreditDashboard> {

        let params = new HttpParams();

        if (debut) {
            params = params.set('debut', debut);
        }

        if (fin) {
            params = params.set('fin', fin);
        }

        return this.http.get<CreditDashboard>(
            `${this.apiUrl}/conseiller/dashboard`,
            { params }
        );
    }
}