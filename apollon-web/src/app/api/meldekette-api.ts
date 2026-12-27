import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

/** Eine untere Meisterschaft, von der Meldungen eingelesen sind (14 M9). */
export interface Herkunft {
  id: number;
  name: string;
  /** Stand laut Datei, null ohne Angabe */
  stand: string | null;
  eingelesenAm: string;
  gemeldet: number;
  /** davon abgemeldet */
  nichtGestartet: number;
  /** davon zählt die Meldung einer anderen Meisterschaft */
  woanders: number;
}

export interface MeldungenUebersicht {
  /** nur bei Meisterschaften über der Vereinsebene */
  aktiv: boolean;
  herkuenfte: Herkunft[];
}

export type MeldungArt = 'NEU' | 'GEAENDERT' | 'DOPPELT' | 'VON_HAND' | 'ENTFAELLT' | 'FEHLER';

export interface MeldungZeile {
  id: string;
  art: MeldungArt;
  name: string;
  klasse: string | null;
  vorher: string | null;
  nachher: string | null;
  vorgewaehlt: boolean;
  waehlbar: boolean;
  hinweis: string | null;
}

export interface MeldungVorschau {
  herkunft: string | null;
  bekannt: boolean;
  stand: string | null;
  aelter: string | null;
  gleich: number;
  zeilen: MeldungZeile[];
  zweistellig: string | null;
  kennung: string;
}

export interface MeldeklassenWahl {
  nummer: number;
  name: string;
  als: string;
  wahl: { wert: string; text: string }[];
}

/** W8: In welcher Klasse und für welches Sportjahr wird weitergemeldet? */
export interface Meldeklassen {
  naechste: string;
  sportjahre: number[];
  sportjahr: number;
  klassen: MeldeklassenWahl[];
}

@Injectable({ providedIn: 'root' })
export class MeldeketteApi {
  private readonly http = inject(HttpClient);

  uebersicht(turnier: number): Observable<MeldungenUebersicht> {
    return this.http.get<MeldungenUebersicht>(`/api/turnier/${turnier}/meldungen`);
  }

  pruefen(turnier: number, datei: File, herkunft: string | null, zweistellig: boolean): Observable<MeldungVorschau> {
    return this.http.post<MeldungVorschau>(`/api/turnier/${turnier}/meldungen/pruefen`, formular(datei, { herkunft, zweistellig }));
  }

  uebernehmen(turnier: number, datei: File, herkunft: string, zweistellig: boolean, wahl: string[], kennung: string): Observable<MeldungenUebersicht> {
    const form = formular(datei, { herkunft, zweistellig, kennung });
    wahl.forEach((w) => form.append('wahl', w));
    return this.http.post<MeldungenUebersicht>(`/api/turnier/${turnier}/meldungen`, form);
  }

  entfernen(turnier: number, herkunft: number): Observable<MeldungenUebersicht> {
    return this.http.delete<MeldungenUebersicht>(`/api/turnier/${turnier}/meldungen/${herkunft}`);
  }

  meldeklassen(turnier: number): Observable<Meldeklassen> {
    return this.http.get<Meldeklassen>(`/api/turnier/${turnier}/meldeklassen`);
  }

  sportjahr(turnier: number, sportjahr: number): Observable<Meldeklassen> {
    return this.http.put<Meldeklassen>(`/api/turnier/${turnier}/meldeklassen`, { sportjahr });
  }

  klasse(turnier: number, nummer: number, als: string): Observable<Meldeklassen> {
    return this.http.put<Meldeklassen>(`/api/turnier/${turnier}/meldeklassen/${nummer}`, { als });
  }
}

function formular(datei: File, werte: Record<string, string | boolean | null>): FormData {
  const form = new FormData();
  form.append('datei', datei, datei.name);
  for (const [k, w] of Object.entries(werte)) if (w !== null) form.append(k, String(w));
  return form;
}
