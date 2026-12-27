import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

/** Angaben, die nur die Ausschreibung braucht (11 L3, SpO 0.7.6.1). Leer heißt null. */
export interface AusschreibungAngaben {
  anschrift: string | null;
  ansprechpartner: string | null;
  angesprochen: string | null;
  sportstaette: string | null;
  startgeld: number | null;
  einspruchsgebuehr: number | null;
  ummeldegebuehr: number | null;
  meldeschluss: string | null;
  meldeweg: string | null;
  bankverbindung: string | null;
  auszeichnung: string | null;
  vorbehalt: string | null;
}

export interface AusschreibungSeiteDaten {
  turnier: string;
  angaben: AusschreibungAngaben;
  vorschlag: {
    angesprochen: string;
    startgeld: number | null;
    einspruchsgebuehr: number | null;
    bankverbindung: string | null;
    auszeichnung: string;
    vorbehalt: string;
  };
  titel: string;
  abschnitte: { ueberschrift: string; zeilen: string[] }[];
  offen: string[];
}

@Injectable({ providedIn: 'root' })
export class AusschreibungApi {
  private readonly http = inject(HttpClient);

  seite(turnier: number): Observable<AusschreibungSeiteDaten> {
    return this.http.get<AusschreibungSeiteDaten>(`/api/turnier/${turnier}/ausschreibung`);
  }

  speichern(turnier: number, a: AusschreibungAngaben): Observable<AusschreibungSeiteDaten> {
    return this.http.put<AusschreibungSeiteDaten>(`/api/turnier/${turnier}/ausschreibung`, a);
  }
}
