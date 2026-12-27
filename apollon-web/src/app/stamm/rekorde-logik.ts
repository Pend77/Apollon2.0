import { RekordAlter, RekordAuswahl, RekordEintrag, RekordFilter, RekordVorschau, RekordZeile } from '../api/rekord-api';

/** Reine Hilfen der Seite „Rekorde“ (07 F1). Fachregeln stehen im Server. */

export const LEERER_FILTER: RekordFilter = {
  regelwerk: '', ebene: '', gebiet: '', runde: '', bogenklasse: '', altersgruppe: '', geschlecht: '', abgeloeste: false,
};

/** Nur gesetzte Werte gehen an den Server. */
export function filterParameter(f: RekordFilter): Record<string, string> {
  const p: Record<string, string> = {};
  for (const [k, v] of Object.entries(f)) {
    if (typeof v === 'boolean') {
      if (v) p[k] = 'true';
    } else if (v) {
      p[k] = v;
    }
  }
  return p;
}

/** Satz über der Vorschau beim Einlesen. */
export function vorschauText(v: Pick<RekordVorschau, 'lesbar' | 'vorhanden' | 'fehler'>): string {
  const teile = [v.lesbar === 1 ? '1 Rekord gelesen' : `${v.lesbar} Rekorde gelesen`];
  if (v.vorhanden) teile.push(v.vorhanden === 1 ? '1 steht schon im Stamm' : `${v.vorhanden} stehen schon im Stamm`);
  if (v.fehler) teile.push(v.fehler === 1 ? '1 Zeile lässt sich nicht lesen' : `${v.fehler} Zeilen lassen sich nicht lesen`);
  return teile.join(', ') + '.';
}

/** Vorschlag für einen neuen Rekord: wie der zuletzt eingetragene, sonst das erste Regelwerk und Landesrekord. */
export function neuerEintrag(a: RekordAuswahl, vorher: RekordEintrag | null): RekordEintrag {
  if (vorher) return { ...vorher, ringe: null, inhaber: '', inhaberVerein: null, ort: null, datum: null, gueltigAb: null };
  const rw = a.regelwerke[0];
  return {
    regelwerk: rw?.schluessel ?? 'DSB',
    runde: rw?.runden[0]?.schluessel ?? '',
    distanzen: null,
    bogenklasse: rw?.bogenklassen[0]?.schluessel ?? '',
    altersgruppe: rw?.altersgruppen[0]?.schluessel ?? '',
    geschlecht: 'MAENNLICH',
    mannschaft: false,
    ebene: 'LAND',
    gebiet: null,
    ringe: null,
    inhaber: '',
    inhaberVerein: null,
    ort: null,
    datum: null,
    gueltigAb: null,
  };
}

/** Ein Rekord der Liste als Eingabe für „Ändern“. */
export function alsEintrag(z: RekordZeile): RekordEintrag {
  return {
    regelwerk: z.regelwerk, runde: z.runde, distanzen: z.distanzen, bogenklasse: z.bogenklasse,
    altersgruppe: z.altersgruppe, geschlecht: z.geschlecht, mannschaft: z.mannschaft, ebene: z.ebene, gebiet: z.gebiet,
    ringe: z.ringe, inhaber: z.inhaber, inhaberVerein: z.inhaberVerein, ort: z.ort, datum: z.datum, gueltigAb: z.gueltigAb,
  };
}

/** Wählbare Geschlechter: männlich und weiblich mit dem Namen der Klasse, gemischt nur bei gemischten Klassen und Teams. */
export function geschlechter(alter: RekordAlter | undefined, mannschaft: boolean): { wert: RekordEintrag['geschlecht']; name: string }[] {
  const out: { wert: RekordEintrag['geschlecht']; name: string }[] = [
    { wert: 'MAENNLICH', name: alter ? alter.nameM : 'männlich' },
    { wert: 'WEIBLICH', name: alter ? alter.nameW : 'weiblich' },
  ];
  if (!alter || alter.gemischt || mannschaft) out.push({ wert: 'GEMISCHT', name: 'gemischt' });
  return out;
}

/** Ändert das Regelwerk und setzt Runde, Bogen und Altersklasse auf das erste des neuen Regelwerks. */
export function regelwerkWechseln(e: RekordEintrag, a: RekordAuswahl, regelwerk: string): RekordEintrag {
  const rw = a.regelwerke.find((r) => r.schluessel === regelwerk);
  if (!rw || regelwerk === e.regelwerk) return { ...e, regelwerk };
  return {
    ...e,
    regelwerk,
    runde: rw.runden[0]?.schluessel ?? '',
    bogenklasse: rw.bogenklassen[0]?.schluessel ?? '',
    altersgruppe: rw.altersgruppen[0]?.schluessel ?? '',
  };
}

/** „21.01.2024“ aus „2024-01-21“. */
export function tag(iso: string | null): string {
  if (!iso) return '';
  const [j, m, t] = iso.split('-');
  return `${t}.${m}.${j}`;
}
