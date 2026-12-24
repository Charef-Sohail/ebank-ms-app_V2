import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import {
    LucideAngularModule,
    HandCoins,
    Plus,
    FileText,
    ClipboardList
} from 'lucide-angular';

@Component({
    selector: 'app-credits',
    standalone: true,
    imports: [CommonModule, LucideAngularModule],
    templateUrl: './credits.html',
    styleUrl: './credits.css'
})
export class CreditsComponent {

    readonly ico = {
        HandCoins,
        Plus,
        FileText,
        ClipboardList
    };

    activeTab: 'depot' | 'historique' | 'conseiller' = 'depot';

}