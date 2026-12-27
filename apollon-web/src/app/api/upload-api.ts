import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

/** Zugang zum Hochladen, das Passwort kommt nie an die Oberfläche. */
export interface UploadEinstellung {
  server: string | null;
  port: number;
  verschluesselt: boolean;
  benutzer: string | null;
  ordner: string | null;
  webadresse: string | null;
  passwortGesetzt: boolean;
  bereit: boolean;
}

export interface UploadAenderung {
  server: string;
  port: number;
  verschluesselt: boolean;
  benutzer: string;
  /** null = das gespeicherte bleibt */
  passwort: string | null;
  ordner: string;
  webadresse: string;
}

/** Ergebnisse ins Internet stellen (14 M16). */
@Injectable({ providedIn: 'root' })
export class UploadApi {
  private readonly http = inject(HttpClient);

  lesen(): Observable<UploadEinstellung> {
    return this.http.get<UploadEinstellung>('/api/upload');
  }

  speichern(a: UploadAenderung): Observable<UploadEinstellung> {
    return this.http.put<UploadEinstellung>('/api/upload', a);
  }

  loeschen(): Observable<void> {
    return this.http.delete<void>('/api/upload');
  }

  testen(): Observable<void> {
    return this.http.post<void>('/api/upload/test', null);
  }

  hochladen(name: string, html: string): Observable<{ datei: string; adresse: string | null }> {
    return this.http.post<{ datei: string; adresse: string | null }>('/api/upload/ergebnisse', { name, html });
  }
}
