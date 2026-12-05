import { HttpClient } from '@angular/common/http';
import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { catchError, map, Observable, of, shareReplay } from 'rxjs';

let laptop$: Observable<boolean> | null = null;

/** Fragt einmal beim Server, ob dieses Gerät der Laptop der Turnierleitung ist. */
export function istLaptop(http: HttpClient): Observable<boolean> {
  laptop$ ??= http.get<{ laptop: boolean }>('/api/system/zugriff').pipe(
    map((z) => z.laptop),
    // ohne Antwort nichts sperren, der Server prüft ohnehin jede Anfrage
    catchError(() => of(true)),
    shareReplay(1),
  );
  return laptop$;
}

/** Für Tests: die gemerkte Antwort vergessen. */
export function zugriffVergessen(): void {
  laptop$ = null;
}

/**
 * Turnierleitung nur am Laptop (README „Sicherheit“). Tablets und Handys landen auf der Startseite in der Eingabe,
 * auf allen anderen Seiten der Turnierleitung bekommen sie einen Hinweis. Geschützt sind die Daten im Server.
 */
export const nurLaptop: CanActivateFn = (route) => {
  const router = inject(Router);
  return istLaptop(inject(HttpClient)).pipe(
    map((ja) => ja || router.parseUrl(route.url.length ? '/nur-laptop' : '/eingabe')),
  );
};
