import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface Urkundenzeile {
  text: string;
  groesse: number;
  fett: boolean;
  abstandMm: number;
}

export interface Urkundenvorlage {
  obenMm: number;
  breiteMm: number;
  mittig: boolean;
  logo: boolean;
  zeilen: Urkundenzeile[];
  unterzeichner: { name: string; funktion: string }[];
}

export type Urkundenbild = 'HINTERGRUND' | 'UNTERSCHRIFT_1' | 'UNTERSCHRIFT_2';

export interface UrkundeEintrag {
  /** SCHLICHT, VORDRUCK oder die Nummer einer eigenen Vorlage */
  schluessel: string;
  name: string;
  eigene: boolean;
  vorlage: Urkundenvorlage;
  bilder: Urkundenbild[];
}

export interface Urkundenuebersicht {
  vorlagen: UrkundeEintrag[];
  platzhalter: { wort: string; bedeutung: string }[];
}

/** Vorlagen für Urkunden (14 M14). */
@Injectable({ providedIn: 'root' })
export class UrkundeApi {
  private readonly http = inject(HttpClient);

  liste(): Observable<Urkundenuebersicht> {
    return this.http.get<Urkundenuebersicht>('/api/urkunden');
  }

  kopieren(quelle: string, name: string): Observable<UrkundeEintrag> {
    return this.http.post<UrkundeEintrag>('/api/urkunden', { quelle, name });
  }

  aendern(schluessel: string, name: string, vorlage: Urkundenvorlage): Observable<UrkundeEintrag> {
    return this.http.put<UrkundeEintrag>(`/api/urkunden/${schluessel}`, { name, vorlage });
  }

  loeschen(schluessel: string): Observable<void> {
    return this.http.delete<void>(`/api/urkunden/${schluessel}`);
  }

  bildSetzen(schluessel: string, art: Urkundenbild, datei: File): Observable<UrkundeEintrag> {
    const form = new FormData();
    form.append('datei', datei, datei.name);
    return this.http.post<UrkundeEintrag>(`/api/urkunden/${schluessel}/bild/${art}`, form);
  }

  bildEntfernen(schluessel: string, art: Urkundenbild): Observable<UrkundeEintrag> {
    return this.http.delete<UrkundeEintrag>(`/api/urkunden/${schluessel}/bild/${art}`);
  }

  vorschau(schluessel: string, entwurf: Urkundenvorlage): Observable<Blob> {
    return this.http.post(`/api/urkunden/${schluessel}/vorschau`, entwurf, { responseType: 'blob' });
  }
}
