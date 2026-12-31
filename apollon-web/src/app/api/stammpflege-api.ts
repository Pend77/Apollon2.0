import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

/** Schützen und Vereine pflegen (14 M4). */
export interface VereinZeile {
  id: number;
  name: string;
  vereinsnummer: string | null;
  landesverband: string | null;
  schuetzen: number;
}

export interface VereinListe {
  vereine: VereinZeile[];
  landesverbaende: { kuerzel: string; name: string }[];
  vorschlaege: { a: VereinZeile; b: VereinZeile }[];
}

export interface VereinVorschau {
  bleibt: string;
  weg: string;
  schuetzen: number;
  mannschaften: number;
  teilnahmen: number;
  hinweise: string[];
}

export interface SchuetzeZeile {
  id: number;
  vorname: string;
  nachname: string;
  geschlecht: 'MAENNLICH' | 'WEIBLICH';
  geburtsdatum: string | null;
  passnummer: string | null;
  vereinId: number | null;
  verein: string | null;
  nation: string | null;
  zuletztAm: string | null;
  ausgeblendet: boolean;
  teilnahmen: number;
}

export type SchuetzeAngaben = Pick<SchuetzeZeile, 'vorname' | 'nachname' | 'geschlecht' | 'geburtsdatum' | 'passnummer' | 'vereinId' | 'nation'>;

export interface SchuetzePaar {
  a: SchuetzeZeile;
  b: SchuetzeZeile;
  grund: string;
}

export interface SchuetzeVorschau {
  bleibt: SchuetzeZeile;
  weg: SchuetzeZeile;
  teilnahmen: string[];
  hoehermeldungen: number;
  hindernis: string | null;
  hinweise: string[];
}

export interface LoeschVorschau {
  schuetze: SchuetzeZeile;
  hindernis: string | null;
  teilnahmen: string[];
  rekorde: string[];
  /** Fotos von Schießzetteln, auf denen er steht, sie werden mit gelöscht. */
  zettelfotos: number;
}

export interface SchuetzeFilter {
  suche: string;
  verein: number | null;
  seitJahren: number | null;
  ausgeblendete: boolean;
}

const BASIS = '/api/stammpflege';

@Injectable({ providedIn: 'root' })
export class StammpflegeApi {
  private readonly http = inject(HttpClient);

  vereine(): Observable<VereinListe> {
    return this.http.get<VereinListe>(`${BASIS}/vereine`);
  }

  vereinAendern(id: number, a: { name: string; vereinsnummer: string | null; landesverband: string | null }): Observable<void> {
    return this.http.put<void>(`${BASIS}/vereine/${id}`, a);
  }

  vereinVorschau(bleibt: number, weg: number): Observable<VereinVorschau> {
    return this.http.get<VereinVorschau>(`${BASIS}/vereine/zusammenfuehren`, { params: { bleibt, weg } });
  }

  vereineZusammenfuehren(bleibt: number, weg: number): Observable<{ sicherung: string | null }> {
    return this.http.post<{ sicherung: string | null }>(`${BASIS}/vereine/zusammenfuehren`, { bleibt, weg });
  }

  vereinLoeschen(id: number): Observable<void> {
    return this.http.delete<void>(`${BASIS}/vereine/${id}`);
  }

  schuetzen(f: SchuetzeFilter): Observable<{ schuetzen: SchuetzeZeile[]; gesamt: number }> {
    const params: Record<string, string | number | boolean> = { suche: f.suche, ausgeblendete: f.ausgeblendete };
    if (f.verein != null) params['verein'] = f.verein;
    if (f.seitJahren != null) params['seitJahren'] = f.seitJahren;
    return this.http.get<{ schuetzen: SchuetzeZeile[]; gesamt: number }>(`${BASIS}/schuetzen`, { params });
  }

  vorschlaege(): Observable<SchuetzePaar[]> {
    return this.http.get<SchuetzePaar[]>(`${BASIS}/schuetzen/vorschlaege`);
  }

  schuetzeAendern(id: number, a: SchuetzeAngaben): Observable<SchuetzeZeile> {
    return this.http.put<SchuetzeZeile>(`${BASIS}/schuetzen/${id}`, a);
  }

  ausblenden(id: number, wert: boolean): Observable<void> {
    return this.http.put<void>(`${BASIS}/schuetzen/${id}/ausgeblendet`, null, { params: { wert } });
  }

  schuetzeVorschau(bleibt: number, weg: number): Observable<SchuetzeVorschau> {
    return this.http.get<SchuetzeVorschau>(`${BASIS}/schuetzen/zusammenfuehren`, { params: { bleibt, weg } });
  }

  schuetzenZusammenfuehren(bleibt: number, weg: number): Observable<{ sicherung: string | null }> {
    return this.http.post<{ sicherung: string | null }>(`${BASIS}/schuetzen/zusammenfuehren`, { bleibt, weg });
  }

  loeschVorschau(id: number): Observable<LoeschVorschau> {
    return this.http.get<LoeschVorschau>(`${BASIS}/schuetzen/${id}/loeschen`);
  }

  schuetzeLoeschen(id: number, rekorde: boolean): Observable<void> {
    return this.http.delete<void>(`${BASIS}/schuetzen/${id}`, { params: { rekorde } });
  }

  auskunft(id: number): string {
    return `${BASIS}/schuetzen/${id}/auskunft.txt`;
  }
}
