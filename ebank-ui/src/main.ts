import { bootstrapApplication } from '@angular/platform-browser';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { registerLocaleData } from '@angular/common';
import fr from '@angular/common/locales/fr';
import { LOCALE_ID } from '@angular/core';
import { App } from './app';
import { loading } from './bank';
registerLocaleData(fr);
bootstrapApplication(App, {
  providers: [provideHttpClient(withInterceptors([loading])), { provide: LOCALE_ID, useValue: 'fr' }],
}).catch(console.error);
