import { AltAngaben, AltMeldung, AltRekordZeile, AltRunde, AltUebernahme, AltVorschau } from '../api/altdaten-api';

export const RUNDEN: { wert: AltRunde; name: string }[] = [
  { wert: 'HALLE', name: 'Halle' }, { wert: 'FREILUFT', name: 'Im Freien' }, { wert: 'FELD', name: 'Feld' }, { wert: 'DREI_D', name: '3D' },
];

const BEREICHE: { wert: AltMeldung['bereich']; name: string }[] = [
  { wert: 'DATEI', name: 'Datei' }, { wert: 'VEREINE', name: 'Vereine' }, { wert: 'SCHUETZEN', name: 'Schützen' },
  { wert: 'REKORDE', name: 'Rekorde' }, { wert: 'TURNIER', name: 'Turnier' },
];

export function anzahl(n: number, eins: string, viele: string): string {
  return `${n} ${n === 1 ? eins : viele}`;
}

/** Angaben, mit denen die erste Vorschau gerechnet ist. */
export function angabenAus(v: AltVorschau): AltAngaben {
  return {
    kennung: v.kennung, namen: {}, neueSchuetzen: [],
    rekorde: v.rekorde ? { ebene: v.rekorde.ebene, gebiet: v.rekorde.gebiet, runden: {}, auswahl: null } : null,
    turnier: v.turnier ? { ...v.turnier.angabe } : null,
  };
}

/**
 * Auswahl nach einem Klick. Vorhandene ohne Frage bleiben vorgemerkt: Ändert das Büro danach die Ebene, sind sie dort
 * vielleicht neu und sollen dann mitkommen.
 */
export function auswahlNach(zeilen: AltRekordZeile[], nr: number, dabei: boolean): number[] {
  const bisher = zeilen.filter((z) => z.gewaehlt || (z.vorhanden && !z.frage)).map((z) => z.nr).filter((n) => n !== nr);
  return dabei ? [...bisher, nr].sort((a, b) => a - b) : bisher;
}

/** Meldungen je Bereich, was nicht mitkommt zuerst. Leere Bereiche fallen weg. */
export function bericht(meldungen: AltMeldung[]): { name: string; fehlt: string[]; hinweise: string[] }[] {
  return BEREICHE.map((b) => {
    const m = meldungen.filter((x) => x.bereich === b.wert);
    return { name: b.name, fehlt: m.filter((x) => x.stufe === 'FEHLT').map((x) => x.text), hinweise: m.filter((x) => x.stufe === 'HINWEIS').map((x) => x.text) };
  }).filter((b) => b.fehlt.length + b.hinweise.length > 0);
}

/** Der ganze Probelauf als Text zum Aufheben. */
export function berichtText(v: AltVorschau): string {
  const z: string[] = [`Altes Apollon einlesen, Probelauf`, `Dateien: ${v.dateien.join(', ')}`, ''];
  const liste = (titel: string, eintraege: string[]) => {
    if (eintraege.length) z.push(titel, ...eintraege.map((e) => `  ${e}`), '');
  };
  liste(`Neue Vereine: ${v.vereineNeu.length}, schon da: ${v.vereineVorhanden}`, v.vereineNeu.length ? v.vereineNeu : ['keine']);
  liste(`Neue Schützen: ${v.schuetzenNeu.length}, schon da: ${v.schuetzenVorhanden}`, v.schuetzenNeu.length ? v.schuetzenNeu : ['keine']);
  if (v.rekorde) {
    liste('Rekorde', v.rekorde.zeilen.map((r) => `${r.nr}. ${r.klasse}, ${r.ringe}, ${r.inhaber}: ${rekordStand(r)}${r.bemerkung ? '. ' + r.bemerkung : ''}`));
  }
  if (v.turnier) {
    const t = v.turnier;
    liste('Turnier', [`${t.angabe.name ?? 'ohne Namen'}, ${t.teilnehmer} Teilnehmer, ${t.mannschaften} Mannschaften: ${t.angabe.uebernehmen ? 'kommt neu' : 'kommt nicht mit'}`,
      ...t.klassen.flatMap((k) => [`${k.name}: ${k.teilnehmer} Teilnehmer, ${k.abweichungen.length ? k.abweichungen.length + ' andere Plätze' : 'alle Plätze gleich'}`,
        ...k.abweichungen.map((a) => `  ${a.name}, ${a.ringe} Ringe: alt Platz ${a.platzAlt ?? '-'}, neu Platz ${a.platzNeu ?? '-'}. ${a.grund ?? ''}`)])]);
  }
  for (const b of bericht(v.meldungen)) {
    liste(`${b.name}, kommt nicht mit`, b.fehlt);
    liste(`${b.name}, Hinweise`, b.hinweise);
  }
  return z.join('\r\n');
}

export function rekordStand(r: AltRekordZeile): string {
  return r.fehler ?? (r.vorhanden ? 'schon da' : r.gewaehlt ? 'kommt neu' : 'kommt nicht mit');
}

/** Ein Satz nach der Übernahme. */
export function ergebnisText(u: AltUebernahme): string {
  const teile = [anzahl(u.vereine, 'Verein', 'Vereine'), anzahl(u.schuetzen, 'Schütze', 'Schützen'), anzahl(u.rekorde, 'Rekord', 'Rekorde')];
  return `Übernommen: ${teile.join(', ')}${u.turnier ? ` und das Turnier „${u.turnier}“` : ''}.`
    + (u.sicherung ? ` Der Stand von vorher liegt als ${u.sicherung} im Ordner sicherungen.` : '');
}
