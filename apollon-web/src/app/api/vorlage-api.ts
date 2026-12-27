import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Ebene, Regelwerk, RekordWahl, Schiessleitung, Turniertyp } from './turnier-api';

/** Woraus ein neues Turnier entstehen kann (07 G1). quelle ist „vorlage:3“ oder „turnier:5“. */
export interface VorlageQuelle {
  quelle: string;
  name: string;
  beschreibung: string;
}

export interface VorlageQuellen {
  vorlagen: VorlageQuelle[];
  turniere: VorlageQuelle[];
}

export interface VorgabeKlasse {
  bogenklasse: string;
  altersgruppe: string;
  geschlecht: string;
  finalgroesse: number;
  durchgang: number | null;
  /** Plätze der Klasse aus der Vorlage (11 L1), fehlt in alten Vorlagen. */
  plaetze?: number | null;
  /** Meldungen im Turnier der Vorlage, Anteil für den Vorschlag der Plätze (04 Nr. 62). */
  meldungen?: number | null;
  /** Klasse, in deren Mannschaft diese schießt (14 M11), fehlt in alten Vorlagen. */
  mannschaftIn?: string | null;
}

/** Scheiben und Plätze aus W1 (11 L1), fehlt in alten Vorlagen. */
export interface Platzplanung {
  scheiben: number | null;
  schuetzenJeScheibe: number | null;
  plaetzeJeKlasse: boolean | null;
  mindestzahlKlasse: number | null;
}

/** Was W1 aus einer Vorlage übernimmt, Schlüssel wie in der Anfrage zum Anlegen. */
export interface Vorbelegung {
  quelle: string;
  quelleName: string;
  regelwerk: Regelwerk;
  runde: string;
  typ: Turniertyp;
  name: string;
  datum: string | null;
  ort: string | null;
  veranstalter: string | null;
  logo?: number | null;
  durchgaenge: number;
  distanzen: number;
  termine: { datum: string; uhrzeit: string | null }[];
  meisterschaft: boolean;
  finale: boolean;
  rekorde: boolean;
  mannschaften: boolean;
  ebene: Ebene | null;
  international: boolean;
  /** Aus der Vorlage (09 K6), null = Vorschlag. */
  schiessleitung?: Schiessleitung | null;
  klassen: VorgabeKlasse[];
  mannschaftsregel: string | null;
  vereinsmannschaften: boolean;
  nurMannschaften?: boolean;
  startgeld: number | null;
  qualiRinge: number | null;
  qualiAnzahl: number | null;
  einladung: string | null;
  bankverbindung: string | null;
  startkarte: string | null;
  startgeldMannschaft?: number | null;
  rekordebenen: RekordWahl[];
  /** was sich nicht übernehmen ließ */
  hinweise: string[];
  vorlage: unknown;
  vorjahr: number | null;
  plaetze?: Platzplanung | null;
}

/** Ein Start im Vorjahr für W2 (07 G1 Punkt 4). */
export interface Vorjahresstart {
  schuetzeId: number;
  name: string;
  verein: string | null;
  bogen: string;
  bogenName: string;
  geschlecht: string;
  geburtsdatum: string | null;
  gemeldet: boolean;
}

export interface Vorjahresvorschlag {
  vorjahrId: number | null;
  vorjahr: string | null;
  schuetzen: Vorjahresstart[];
}

export interface Vorjahresmeldung {
  name: string;
  klasse: string | null;
  fehler: string | null;
}

@Injectable({ providedIn: 'root' })
export class VorlageApi {
  private readonly http = inject(HttpClient);

  quellen(): Observable<VorlageQuellen> {
    return this.http.get<VorlageQuellen>('/api/vorlagen');
  }

  vorbelegung(quelle: string, datum: string | null): Observable<Vorbelegung> {
    const params: Record<string, string> = { quelle };
    if (datum) params['datum'] = datum;
    return this.http.get<Vorbelegung>('/api/vorlagen/vorbelegung', { params });
  }

  speichern(turnier: number, name: string, ersetzen: boolean): Observable<VorlageQuelle> {
    return this.http.post<VorlageQuelle>('/api/vorlagen', { turnier, name, ersetzen });
  }

  importieren(datei: File, ersetzen: boolean): Observable<VorlageQuelle> {
    const form = new FormData();
    form.append('datei', datei, datei.name);
    return this.http.post<VorlageQuelle>('/api/vorlagen/import', form, { params: { ersetzen: String(ersetzen) } });
  }

  loeschen(id: number): Observable<void> {
    return this.http.delete<void>(`/api/vorlagen/${id}`);
  }

  vorjahr(turnier: number): Observable<Vorjahresvorschlag> {
    return this.http.get<Vorjahresvorschlag>(`/api/turnier/${turnier}/vorjahr`);
  }

  vorjahrMelden(turnier: number, schuetzen: { schuetzeId: number; bogen: string }[]): Observable<Vorjahresmeldung[]> {
    return this.http.post<Vorjahresmeldung[]>(`/api/turnier/${turnier}/vorjahr/melden`, { schuetzen });
  }
}

/** Datei-Adresse einer Vorlage zum Herunterladen, aus „vorlage:3“. */
export function vorlageDatei(quelle: string): string {
  return `/api/vorlagen/${quelle.slice('vorlage:'.length)}/datei`;
}

/** 409 mit „ersetzen“: Eine Vorlage dieses Namens gibt es schon. */
export function istNameVergeben(err: unknown): boolean {
  const e = err as { status?: number; error?: { ersetzen?: boolean } };
  return e?.status === 409 && !!e.error?.ersetzen;
}
