import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { PflockFarbe } from '../shared/pflock';
import { Turniertyp } from './turnier-api';

/** NUR_NEUE: Nachmeldungen auf freie Plätze, die bestehende Einteilung bleibt. */
export type Verteilung = 'AUSLOSEN' | 'MELDEREIHENFOLGE' | 'NUR_NEUE' | 'ERSTE_RUNDE';

export interface Platz {
  position: string;
  teilnehmerId: number;
  name: string;
  verein: string | null;
  klasse: string;
  auflage: string | null;
  /** nur im Parcours (14 M6) */
  pflock?: PflockFarbe | null;
  /** nur im reinen Mannschaftsturnier (07 H2) */
  mannschaft?: string | null;
}

/** Ein Wertungsbereich, Maße in cm auf der Scheibe 130 × 130. */
export interface Kreis {
  x: number;
  y: number;
  durchmesser: number;
}

/** Eine aufgezogene Auflage mit den Schützen darauf (07 K2, K3). Die Lage kommt aus dem Fachkern. */
export interface Figur {
  auflage: string;
  kurz: string;
  /** null = eine Auflage für die ganze Scheibe. */
  haelfte: 'LINKS' | 'RECHTS' | null;
  /** „A“, „A C“ oder „A B C D“. */
  buchstaben: string;
  kreise: Kreis[];
}

/** Auflage einer Hälfte (LINKS für A und C, RECHTS für B und D) oder der ganzen Scheibe (haelfte null). */
export interface Bild {
  haelfte: 'LINKS' | 'RECHTS' | null;
  auflage: string;
  kurz: string;
  platzbedarf: 'GANZE_SCHEIBE' | 'HAELFTE_GETEILT' | 'HAELFTE_EINZELN';
  positionen: string[];
  anzahl: number;
}

export interface Scheibe {
  nummer: number;
  auflage: string | null;
  entfernung: number | null;
  plaetze: Platz[];
  bilder?: Bild[];
  figuren?: Figur[];
  /** z. B. „Die rechte Hälfte ist frei.“ */
  hinweis?: string | null;
}

export interface DurchgangPlan {
  nummer: number;
  scheiben: Scheibe[];
  ohnePlatz: Platz[];
  /** auflagen: wie viele aufgezogen werden, bei 60ern eine je Hälfte, bei 122 cm eine je Scheibe. */
  material: { auflage: string; schuetzen: number; scheiben: number; auflagen?: number }[];
  warnungen: string[];
  /** Beginn der Startgruppe ohne Zeitzone, null = noch offen (07 C1). */
  startzeit?: string | null;
  /** Warnung, wenn die Entfernungen nicht zur Schießleitung hin sortiert liegen (09 K6), sonst null. */
  sortierung?: string | null;
}

export interface Scheibenplan {
  typ: Turniertyp;
  scheibenwort: string;
  proScheibeVorschlag: number;
  maxProScheibe: number;
  maxScheiben: number;
  durchgaenge: DurchgangPlan[];
  /** "m" oder "yd". */
  entfernungEinheit?: string;
  /** Zweite Runde (14 M20): die Gruppen lassen sich nach der ersten bilden. */
  zweiteRunde?: boolean;
  /** LINKS (bei Scheibe 1) oder RECHTS (bei der letzten Scheibe), null = nicht sortiert (09 K6). */
  schiessleitung?: 'LINKS' | 'RECHTS' | null;
  /** Klassen, für die das Regelwerk keinen Pflock nennt (04 Nr. 68). */
  pflockOffen?: { nummer: number; klasse: string; pflock: PflockFarbe | null }[];
  pflockWahl?: PflockFarbe[];
}

/** Vorschlag der Klasseneröffnung (DBSV WKO 1.11.2). zusammenlegen = mit einem Klick übernehmbar. */
export interface Eroeffnungsvorschlag {
  klasseNummer: number;
  klasse: string;
  meldungen: number;
  mindestens: number;
  art: 'AUFRUECKEN' | 'ANDERES_GESCHLECHT' | 'KEIN_ZIEL';
  zielNummer: number | null;
  ziel: string | null;
  wildcard: boolean;
  zusammenlegen: boolean;
  text: string;
  /** Wer noch eine Wildcard für die höhere Klasse bekommen darf (WKO 1.11.2). */
  wildcards: { teilnehmer: number; name: string; verein: string | null; vorleistung: number | null }[];
}

export interface Eroeffnung {
  aktiv: boolean;
  mindestens: number;
  mindestensJugend: number;
  vorgabe: number;
  vorgabeJugend: number;
  vorschlaege: Eroeffnungsvorschlag[];
}

/** Limitrechner einer Klasse (04_Offene_Fragen Nr. 42). */
export interface KlassenLimit {
  nummer: number;
  klasse: string;
  meldungen: number;
  ohneVorleistung: number;
  /** Anteil an allen Meldungen in Prozent. */
  anteil: number;
  scheiben: number;
  /** true = Vorschlag nach Anteil, false = eigene Zahl. */
  scheibenVorschlag: boolean;
  plaetze: number;
  /** true = die in Station 1 verteilten Plätze der Klasse */
  plaetzeAusStation1?: boolean;
  /** Limit, null = alle bekommen einen Platz. */
  ringe: number | null;
  zugelassen: number;
  grenzfall: boolean;
  ringeHoeher: number | null;
  zugelassenHoeher: number;
  /** Bestätigtes Limit, null ohne Bestätigung. */
  bestaetigt: number | null;
  /** Wegen des Limits abgemeldet. */
  abgemeldet: number;
  text: string;
}

export interface Limitrechner {
  aktiv: boolean;
  scheiben: number | null;
  jeScheibe: number;
  verteilt: number;
  ohneVorleistung: number;
  klassen: KlassenLimit[];
  /** Scheiben und Schützen je Scheibe stammen aus Station 1 und sind noch nicht eingegeben (11 L1). */
  ausStation1?: boolean;
  /** Summe der Plätze aller Klassen */
  verteiltPlaetze?: number;
  /** Vorschlag sind die in Station 1 verteilten Plätze je Klasse, sonst der Anteil der Meldungen */
  nachStation1?: boolean;
}

@Injectable({ providedIn: 'root' })
export class PlanungApi {
  private readonly http = inject(HttpClient);

  plan(turnier: number): Observable<Scheibenplan> {
    return this.http.get<Scheibenplan>(`/api/turnier/${turnier}/scheibenplan`);
  }

  erstellen(turnier: number, proScheibe: number, verteilung: Verteilung, durchgang: number | null = null): Observable<Scheibenplan> {
    return this.http.post<Scheibenplan>(`/api/turnier/${turnier}/scheibenplan/erstellen`, { proScheibe, verteilung, durchgang });
  }

  eroeffnung(turnier: number): Observable<Eroeffnung> {
    return this.http.get<Eroeffnung>(`/api/turnier/${turnier}/eroeffnung`);
  }

  mindestzahlen(turnier: number, mindestens: number | null, mindestensJugend: number | null): Observable<Eroeffnung> {
    return this.http.put<Eroeffnung>(`/api/turnier/${turnier}/eroeffnung/mindestzahlen`, { mindestens, mindestensJugend });
  }

  wildcard(turnier: number, klasseNummer: number, teilnehmer: number): Observable<Eroeffnung> {
    return this.http.post<Eroeffnung>(`/api/turnier/${turnier}/eroeffnung/wildcard`, { klasseNummer, teilnehmer });
  }

  eroeffnungBestaetigen(turnier: number, klasseNummer: number): Observable<Eroeffnung> {
    return this.http.post<Eroeffnung>(`/api/turnier/${turnier}/eroeffnung/bestaetigen`, { klasseNummer });
  }

  limit(turnier: number): Observable<Limitrechner> {
    return this.http.get<Limitrechner>(`/api/turnier/${turnier}/limit`);
  }

  /** Scheiben und Schützen je Scheibe. klassen: Nummer zu Scheiben, null nimmt den Vorschlag. */
  limitPlanung(turnier: number, scheiben: number | null, jeScheibe: number | null,
               klassen: Record<number, number | null> = {}, klassenZuruecksetzen = false): Observable<Limitrechner> {
    return this.http.put<Limitrechner>(`/api/turnier/${turnier}/limit`, { scheiben, jeScheibe, klassen, klassenZuruecksetzen });
  }

  /** Limit einer Klasse bestätigen. Wer darunter liegt, wird abgemeldet. null = alle starten. */
  limitBestaetigen(turnier: number, klasseNummer: number, ringe: number | null): Observable<Limitrechner> {
    return this.http.post<Limitrechner>(`/api/turnier/${turnier}/limit/bestaetigen`, { klasseNummer, ringe });
  }

  setzen(turnier: number, teilnehmerId: number, scheibe: number | null, position: string | null): Observable<Scheibenplan> {
    return this.http.post<Scheibenplan>(`/api/turnier/${turnier}/scheibenplan/setzen`, { teilnehmerId, scheibe, position });
  }

  /** Pflock einer Klasse, für die das Regelwerk keinen nennt. null = keiner. */
  pflock(turnier: number, klasse: number, pflock: PflockFarbe | null): Observable<Scheibenplan> {
    return this.http.put<Scheibenplan>(`/api/turnier/${turnier}/scheibenplan/klassen/${klasse}/pflock`, { pflock });
  }

  /** „Scheibenplan neu sortieren“ (09 K6): Scheiben zur Schießleitung hin neu nummerieren. */
  sortieren(turnier: number, startgruppe: number): Observable<Scheibenplan> {
    return this.http.post<Scheibenplan>(`/api/turnier/${turnier}/scheibenplan/startgruppe/${startgruppe}/sortieren`, {});
  }

  /** „Wann geht es los?“ Uhrzeit null = noch offen. */
  startzeit(turnier: number, startgruppe: number, datum: string | null, uhrzeit: string | null): Observable<Scheibenplan> {
    return this.http.put<Scheibenplan>(`/api/turnier/${turnier}/scheibenplan/startgruppe/${startgruppe}/startzeit`, { datum, uhrzeit });
  }
}
