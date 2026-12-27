import { ExportBeispiel, ExportFeld, ExportSpalte, ExportVorlage, Zeilenart } from '../../api/export-api';

export const TAG = 'dd.MM.yyyy';

export const DATUMSFORMATE: { muster: string; text: string }[] = [
  { muster: TAG, text: '31.12.2010' },
  { muster: 'yyyy-MM-dd', text: '2010-12-31' },
  { muster: 'MM/dd/yyyy', text: '12/31/2010' },
  { muster: 'yyyyMMdd', text: '20101231' },
  { muster: 'yyyy', text: 'Nur das Jahr' },
];

export function leereVorlage(zeilen: Zeilenart): ExportVorlage {
  return { name: '', zeilen, datei: 'EXCEL', trennzeichen: ';', kopfzeile: true, zeichensatz: 'windows-1252', spalten: [] };
}

/** Neue Spalte zu einem Feld. Die Überschrift ist die Bezeichnung ohne den Zusatz in Klammern. */
export function spalteAus(f: ExportFeld): ExportSpalte {
  return { ueberschrift: f.name.replace(/\s*\(.*\)$/, ''), feld: f.schluessel, festwert: null, format: f.datum ? TAG : null };
}

export function festeSpalte(): ExportSpalte {
  return { ueberschrift: '', feld: null, festwert: '', format: null };
}

/** Schiebt eine Spalte um eins nach oben (-1) oder unten (1). Am Rand bleibt alles, wie es ist. */
export function verschoben(spalten: ExportSpalte[], i: number, um: -1 | 1): ExportSpalte[] {
  const j = i + um;
  if (j < 0 || j >= spalten.length) return spalten;
  const neu = [...spalten];
  [neu[i], neu[j]] = [neu[j], neu[i]];
  return neu;
}

/** Wechselt das Feld einer Spalte, die Überschrift bleibt. „“ heißt fester Text. */
export function feldGewechselt(s: ExportSpalte, schluessel: string, felder: ExportFeld[]): ExportSpalte {
  const f = felder.find((x) => x.schluessel === schluessel);
  if (!f) return { ...s, feld: null, festwert: s.festwert ?? '', format: null };
  return { ...s, feld: f.schluessel, festwert: null, format: f.datum ? (s.format ?? TAG) : null };
}

/** Spalten aus der Beispieldatei des Zielsystems ersetzen die bisherigen. */
export function mitBeispiel(v: ExportVorlage, b: ExportBeispiel): ExportVorlage {
  return { ...v, datei: b.datei, kopfzeile: true, spalten: b.spalten };
}

/** Welche der unbekannten Überschriften stehen noch als leere Spalte da? */
export function nochLeer(spalten: ExportSpalte[], ohneFeld: string[]): string[] {
  return ohneFeld.filter((u) => spalten.some((s) => s.ueberschrift === u && s.feld === null && !s.festwert));
}

/** Was vor dem nächsten Schritt noch fehlt. Alles andere prüft der Server bei der Vorschau. */
export function spaltenFehler(v: ExportVorlage): string[] {
  if (!v.spalten.length) return ['Welche Spalten soll die Datei haben? Bitte mindestens eine hinzufügen.'];
  const ohne = v.spalten.flatMap((s, i) => (s.ueberschrift.trim() ? [] : [i + 1]));
  return v.kopfzeile && ohne.length ? [`Wie heißt Spalte ${ohne.join(', ')}? Bitte eine Überschrift eintragen.`] : [];
}

export function beschreibung(v: ExportVorlage): string {
  const n = v.spalten.length;
  return `Eine Zeile je ${v.zeilen === 'EINZEL' ? 'Schütze' : 'Mannschaft'}, ${n} ${n === 1 ? 'Spalte' : 'Spalten'}`;
}
