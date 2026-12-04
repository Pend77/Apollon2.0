import { ZaehlerFeld } from './eingabe-api';
import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export type ZettelStatus = 'OFFEN' | 'OK' | 'ABWEICHUNG';

/** Ein Zettel: Startgruppe, Scheibe und Durchgang. */
export interface Blatt {
  startgruppe: number;
  scheibe: number;
  durchgang: number;
  status: ZettelStatus;
  schuetzen: number;
}

export interface ZettelUebersicht {
  scheibenwort: string;
  zaehler1: string;
  zaehler2: string;
  zaehler3?: string | null;
  /** Zähler, die vom Zettel abgetippt werden (07 B3). */
  zaehlerFelder: ZaehlerFeld[];
  startgruppen: number;
  blaetter: Blatt[];
  offen: number;
  abweichungen: number;
  ok: number;
}

export interface Werte {
  ringe: number;
  zaehler1: number;
  zaehler2: number;
  zaehler3?: number;
}

export interface ZettelZeile {
  teilnehmerId: number;
  position: string;
  name: string;
  klasse: string;
  tabletFertig: boolean;
  zettel: Werte | null;
  /** Erst sichtbar, wenn der Zettel für diesen Schützen erfasst ist. */
  tablet: Werte | null;
  gleich: boolean | null;
}

export interface BlattDaten {
  startgruppe: number;
  scheibe: number;
  durchgang: number;
  zeilen: ZettelZeile[];
  naechstesOffenes: Blatt | null;
}

@Injectable({ providedIn: 'root' })
export class ZettelApi {
  private readonly http = inject(HttpClient);

  uebersicht(turnier: number): Observable<ZettelUebersicht> {
    return this.http.get<ZettelUebersicht>(`/api/turnier/${turnier}/zettel`);
  }

  blatt(turnier: number, b: { startgruppe: number; scheibe: number; durchgang: number }): Observable<BlattDaten> {
    return this.http.get<BlattDaten>(`/api/turnier/${turnier}/zettel/${b.startgruppe}/${b.scheibe}/${b.durchgang}`);
  }

  speichern(turnier: number, b: BlattDaten, eintraege: { teilnehmerId: number; ringe: number | null; zaehler1: number | null; zaehler2: number | null; zaehler3?: number | null }[]): Observable<BlattDaten> {
    return this.http.put<BlattDaten>(`/api/turnier/${turnier}/zettel/${b.startgruppe}/${b.scheibe}/${b.durchgang}`, { eintraege });
  }

  entscheiden(turnier: number, teilnehmerId: number, durchgang: number, gilt: 'ZETTEL' | 'TABLET'): Observable<BlattDaten> {
    return this.http.post<BlattDaten>(`/api/turnier/${turnier}/zettel/entscheiden`, { teilnehmerId, durchgang, gilt });
  }
}
