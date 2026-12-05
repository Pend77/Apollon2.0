import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

/** Kann die KI gerade helfen? (07 I1 Punkt 3) */
export interface KiStatus {
  eingerichtet: boolean;
  erreichbar: boolean;
  modell: string;
  /** warum es nicht geht, sonst null */
  hinweis: string | null;
}

/** Einstellungen der KI. Den Schlüssel selbst gibt der Server nie heraus. */
export interface KiEinstellung {
  schluesselGesetzt: boolean;
  modell: string;
  proxy: string | null;
  modelle: string[];
}

/** schluessel: undefined = bleibt, leer = löschen */
export interface KiAenderung {
  schluessel?: string;
  modell: string;
  proxy: string | null;
}

@Injectable({ providedIn: 'root' })
export class KiApi {
  private readonly http = inject(HttpClient);

  status(): Observable<KiStatus> {
    return this.http.get<KiStatus>('/api/ki/status');
  }

  einstellung(): Observable<KiEinstellung> {
    return this.http.get<KiEinstellung>('/api/ki/einstellung');
  }

  speichern(a: KiAenderung): Observable<KiEinstellung> {
    return this.http.put<KiEinstellung>('/api/ki/einstellung', a);
  }
}
