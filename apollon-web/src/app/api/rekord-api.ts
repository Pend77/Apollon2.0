import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

/** Eingabe eines Rekords (07 F1). Schlüssel des Regelwerks wie bei den Klassen. */
export interface RekordEintrag {
  regelwerk: string;
  runde: string;
  /** Zahl der Durchgänge, null = gilt für jede Zahl */
  distanzen: number | null;
  bogenklasse: string;
  altersgruppe: string;
  geschlecht: 'MAENNLICH' | 'WEIBLICH' | 'GEMISCHT';
  mannschaft: boolean;
  ebene: string;
  gebiet: string | null;
  ringe: number | null;
  inhaber: string;
  inhaberVerein: string | null;
  ort: string | null;
  datum: string | null;
  gueltigAb: string | null;
}

/** Ein Rekord der Liste mit Namen und Ablösung. */
export interface RekordZeile extends RekordEintrag {
  id: number;
  regelwerkName: string;
  rundeName: string;
  klasseName: string;
  ebeneName: string;
  kuerzel: string;
  ringe: number;
  /** id des Nachfolgers, null = gilt */
  abgeloestDurch: number | null;
  abgeloestText: string | null;
}

export interface RekordAenderung {
  zeitpunkt: string;
  geraet: string | null;
  betrifft: string;
  feld: string;
  alt: string | null;
  neu: string | null;
}

export interface RekordWert {
  schluessel: string;
  name: string;
}

export interface RekordAlter {
  schluessel: string;
  nameM: string;
  nameW: string;
  gemischt: boolean;
}

export interface RekordRegelwerk {
  schluessel: string;
  name: string;
  runden: RekordWert[];
  bogenklassen: RekordWert[];
  altersgruppen: RekordAlter[];
}

export interface RekordEbene {
  schluessel: string;
  name: string;
  kuerzel: string;
  mitGebiet: boolean;
}

export interface RekordAuswahl {
  regelwerke: RekordRegelwerk[];
  ebenen: RekordEbene[];
  gebiete: string[];
}

export interface RekordFilter {
  regelwerk: string;
  ebene: string;
  gebiet: string;
  runde: string;
  bogenklasse: string;
  altersgruppe: string;
  geschlecht: string;
  abgeloeste: boolean;
}

export interface RekordVorschauzeile {
  zeile: number;
  text: string;
  fehler: string | null;
  eintrag: RekordEintrag | null;
  anzeige: RekordZeile | null;
  /** genau dieser Rekord steht schon im Stamm */
  vorhanden: boolean;
  /** geltender Rekord im Stamm für dieselbe Ebene, Runde und Klasse */
  bisher: RekordZeile | null;
}

export interface RekordVorschau {
  kopf: string[];
  spalten: Record<string, number>;
  spaltenNamen: RekordWert[];
  zeilen: RekordVorschauzeile[];
  lesbar: number;
  fehler: number;
  vorhanden: number;
}

/** Was für alle Zeilen einer Datei gilt, solange die Datei es nicht selbst sagt. */
export interface RekordVorgabe {
  regelwerk: string;
  ebene: string;
  gebiet: string;
  runde: string;
  distanzen: number | null;
}

@Injectable({ providedIn: 'root' })
export class RekordApi {
  private readonly http = inject(HttpClient);

  liste(params: Record<string, string>): Observable<RekordZeile[]> {
    return this.http.get<RekordZeile[]>('/api/rekorde', { params });
  }

  auswahl(): Observable<RekordAuswahl> {
    return this.http.get<RekordAuswahl>('/api/rekorde/auswahl');
  }

  /** Änderungen von Hand und aus Dateien, neueste zuerst (14 M23) */
  aenderungen(): Observable<RekordAenderung[]> {
    return this.http.get<RekordAenderung[]>('/api/rekorde/aenderungen');
  }

  anlegen(e: RekordEintrag): Observable<RekordZeile> {
    return this.http.post<RekordZeile>('/api/rekorde', e);
  }

  aendern(id: number, e: RekordEintrag): Observable<RekordZeile> {
    return this.http.put<RekordZeile>(`/api/rekorde/${id}`, e);
  }

  loeschen(id: number): Observable<void> {
    return this.http.delete<void>(`/api/rekorde/${id}`);
  }

  /** CSV oder Excel lesen, speichert nichts. Spalten von Hand als Index, sonst an der Kopfzeile erkannt. */
  vorschau(datei: File, vorgabe: RekordVorgabe, spalten: Record<string, number>): Observable<RekordVorschau> {
    const form = new FormData();
    form.append('datei', datei, datei.name);
    const params: Record<string, string> = { regelwerk: vorgabe.regelwerk };
    if (vorgabe.ebene) params['ebene'] = vorgabe.ebene;
    if (vorgabe.gebiet.trim()) params['gebiet'] = vorgabe.gebiet.trim();
    if (vorgabe.runde) params['runde'] = vorgabe.runde;
    if (vorgabe.distanzen) params['distanzen'] = String(vorgabe.distanzen);
    for (const [k, v] of Object.entries(spalten)) params[k] = String(v);
    return this.http.post<RekordVorschau>('/api/rekorde/vorschau', form, { params });
  }

  /** Welche Rekorde in einem Turnier zählen (07 F2). */
  wertung(turnier: number): Observable<{ beschreibung: string }> {
    return this.http.get<{ beschreibung: string }>(`/api/turnier/${turnier}/rekordwertung`);
  }

  /** Neue Rekorde eines Turniers (07 F3). */
  neue(turnier: number): Observable<NeueRekorde> {
    return this.http.get<NeueRekorde>(`/api/turnier/${turnier}/neue-rekorde`);
  }

  /** Nimmt einen Rekord zurück, der nicht mehr zu den Ergebnissen passt (13 B6). */
  neueZuruecknehmen(turnier: number, id: number): Observable<NeueRekorde> {
    return this.http.delete<NeueRekorde>(`/api/turnier/${turnier}/neue-rekorde/${id}`);
  }

  /** Übernimmt die gewählten neuen Rekorde in den Stamm. */
  neueUebernehmen(turnier: number, kennungen: string[]): Observable<NeueRekorde> {
    return this.http.post<NeueRekorde>(`/api/turnier/${turnier}/neue-rekorde/uebernehmen`, { kennungen });
  }

  uebernehmen(eintraege: RekordEintrag[]): Observable<{ neu: number; vorhanden: number }> {
    return this.http.post<{ neu: number; vorhanden: number }>('/api/rekorde/uebernehmen', { eintraege });
  }
}

/** Ein neuer Rekord eines Turniers für W8 (07 F3). */
export interface NeuerRekord {
  kennung: string;
  ebene: string;
  kuerzel: string;
  gebiet: string | null;
  klasse: string;
  mannschaft: boolean;
  inhaber: string;
  verein: string | null;
  ringe: number;
  bisherRinge: number;
  bisherInhaber: string;
  bisherDatum: string | null;
  /** stellt den Rekord nur ein */
  gleichstand: boolean;
  /** bestes Ergebnis für diesen Rekord im Turnier */
  vorgeschlagen: boolean;
  hinweis: string | null;
  uebernommen: boolean;
}

/** Übernommener Rekord, der nicht mehr zu den Ergebnissen passt (13 B6). */
export interface UeberholterRekord {
  id: number;
  kuerzel: string;
  gebiet: string | null;
  klasse: string;
  inhaber: string;
  verein: string | null;
  ringe: number;
  grund: string;
}

export interface NeueRekorde {
  abgeschlossen: boolean;
  /** das Turnier prüft Rekorde (W1) */
  pruefung: boolean;
  rekorde: NeuerRekord[];
  ueberholt: UeberholterRekord[];
}
