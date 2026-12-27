import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import { provideRouter, withComponentInputBinding, withNavigationErrorHandler, withRouterConfig } from '@angular/router';

import { routes } from './app.routes';
import { ablaufInterceptor } from './ablauf/ablauf-stand';
import { begruendungInterceptor } from './wizard/shared/begruendung';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideHttpClient(withFetch(), withInterceptors([begruendungInterceptor, ablaufInterceptor])),
    provideRouter(routes, withComponentInputBinding(),
      // Die Seiten eines Turniers liegen unter dem Rahmen und brauchen dessen Turniernummer
      withRouterConfig({ paramsInheritanceStrategy: 'always' }),
      // Nach einem Update heißen die nachgeladenen Dateien anders. Dann einmal frisch vom Laptop laden.
      withNavigationErrorHandler((e) => {
        if (/dynamically imported module|module script/i.test(String((e.error as Error)?.message ?? e.error))) location.assign(e.url);
      })),
  ],
};
