import { AnlageAnfrage, Ebene, Einstellungen, GruppenAnfrage, KlasseSperre, KlassenVorschlag, Regelwerk, RekordWahl, Schiessleitung, Turniertyp, TypVorschlag, PlatzAnfrage } from '../../api/turnier-api';
import { VorgabeKlasse, Vorbelegung } from '../../api/vorlage-api';

/**
 * Zwischenstand von Wizard 1. Wird bei jeder Eingabe im Browser gemerkt,
 * damit der Wizard jederzeit verlassen und später fortgesetzt werden kann.
 * Die Fachregeln stehen im Server. Hier stehen nur Vorbelegungen der Oberfläche.
 */
export interface KlassenWahl {
  vorschlag: KlassenVorschlag;
  gewaehlt: boolean;
  finalgroesse: number;
  /** In welchem Durchgang die Klasse schießt. null = frei, jeder Schütze wird einzeln zugeordnet. */
  durchgang: number | null;
  /** Plätze der Klasse (11 L1), null = noch nicht eingetragen. */
  plaetze?: number | null;
  /** Meldungen im Turnier der Vorlage, Anteil für den Vorschlag (04 Nr. 62). */
  meldungen?: number | null;
  /** Klasse, in deren Mannschaft diese schießt (14 M11), null = noch nicht gefragt. */
  mannschaftIn?: string | null;
  /** Nur beim Ändern eines angelegten Turniers: was an dieser Klasse nicht mehr geht (14 M3). */
  sperre?: KlasseSperre;
}

/** Tag und Uhrzeit eines Durchgangs. Meisterschaften laufen oft über mehrere Tage. */
export interface Termin {
  datum: string;
  uhrzeit: string;
}

export interface Entwurf {
  schritt: number;
  /** Regelwerk, Vorschlag DSB (07 Aufgabe B7). */
  regelwerk: Regelwerk;
  /** Schlüssel der Runde im Regelwerk. null = die Runde des DSB zur Turnierart. */
  runde: string | null;
  typ: Turniertyp;
  name: string;
  nameGeaendert: boolean;
  datum: string;
  ort: string;
  veranstalter: string;
  /** Logo aus dem Stamm (14 M13), fehlt in alten Entwürfen. */
  logo?: number | null;
  durchgaenge: number;
  distanzen: number;
  /** Tag und Uhrzeit je Durchgang. Uhrzeit leer = noch offen. */
  termine: Termin[];
  meisterschaft: boolean;
  finale: boolean;
  rekorde: boolean;
  /** Welche Rekorde zählen hier (07 F2). Fehlt in Entwürfen von früher. */
  rekordebenen?: RekordWahl[];
  /** Schützen starten für verschiedene Länder, Listen zeigen Flaggen (07 C5). */
  international: boolean;
  /** Wo die Schießleitung steht (09 K6). Fehlt oder null = Vorschlag des Servers. */
  schiessleitung?: Schiessleitung | null;
  mannschaften: boolean;
  /** Reines Mannschaftsturnier (07 H2): keine Einzelwertung, eine Mannschaft je Scheibe. */
  nurMannschaften?: boolean;
  /** Klassen des folgenden Sportjahres (SpO 0.1.5). Wird aus dem Vorschlag gefüllt, bis der Benutzer selbst wählt. */
  folgendesSportjahr: boolean;
  sportjahrGewaehlt: boolean;
  /** Ebene der Meisterschaft, bei Meisterschaft Pflicht (SpO 0.1.5). */
  ebene: Ebene | null;
  /** Für welche Turnierart und Meisterschaft die Klassenliste geladen wurde. */
  klassenFuer: string | null;
  klassen: KlassenWahl[];
  mannschaftsregel: string | null;
  vereinsmannschaften: boolean;
  startgeld: number | null;
  /** je Mannschaft (14 M10), fehlt in Entwürfen von früher */
  startgeldMannschaft?: number | null;
  qualiRinge: number | null;
  qualiAnzahl: number | null;
  einladung: string;
  bankverbindung: string;
  startkarte: string;
  meisterschaftUebernommen: boolean;
  /** Vorlage oder Turnier des Vorjahres, aus dem der Entwurf gefüllt wurde (07 G1). Geht beim Anlegen mit. */
  vorlage?: unknown;
  vorlageName?: string | null;
  vorjahr?: number | null;
  /** Klassen der Vorlage. Werden angewendet, sobald die Klassen vom Server geladen sind. */
  klassenVorgabe?: VorgabeKlasse[] | null;
  /** Scheiben für das ganze Turnier, null = keine Angabe (11 L1, 04 Nr. 61). */
  scheiben?: number | null;
  /** Schützen je Scheibe, Vorschlag 4. */
  schuetzenJeScheibe?: number;
  /** Plätze auf die Klassen verteilen, auch bei Vereinsturnieren vorgewählt (04 Nr. 63). */
  plaetzeJeKlasse?: boolean;
  /** So viele Schützen braucht eine Klasse, Vorschlag 3 (04 Nr. 63). null = keine Prüfung. */
  mindestzahl?: number | null;
  /** Hatte die Vorlage ein Finale? Nur dann gilt ihre Finalgröße 0 als „kein Finale“ (11 L2 Punkt 6). */
  vorgabeMitFinale?: boolean | null;
}

export const SPEICHER_SCHLUESSEL = 'apollon.wizard1.entwurf';

export const SCHRITTE = [
  { nummer: 1, frage: 'Nach welchen Regeln und welche Runde wird geschossen?' },
  { nummer: 2, frage: 'Wie heißt das Turnier?' },
  { nummer: 3, frage: 'Wie läuft das Turnier ab?' },
  { nummer: 4, frage: 'Was gehört zum Turnier dazu?' },
  { nummer: 5, frage: 'Welche Klassen werden angeboten?' },
  { nummer: 6, frage: 'Wie werden Mannschaften gebildet?' },
  { nummer: 7, frage: 'Was gilt für die Meisterschaft?' },
  { nummer: 8, frage: 'Ist alles richtig eingestellt?' },
] as const;

/** Nächster Samstag ab heute, als Vorschlag für das Datum. */
export function naechsterSamstag(heute: Date = new Date()): string {
  const d = new Date(heute.getFullYear(), heute.getMonth(), heute.getDate());
  d.setDate(d.getDate() + ((6 - d.getDay() + 7) % 7 || 7));
  return isoDatum(d);
}

export function isoDatum(d: Date): string {
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const t = String(d.getDate()).padStart(2, '0');
  return `${d.getFullYear()}-${m}-${t}`;
}

export function namensvorschlag(typBezeichnung: string, datum: string): string {
  return `Vereinsturnier ${typBezeichnung} ${datum.slice(0, 4)}`;
}

export function neuerEntwurf(heute: Date = new Date()): Entwurf {
  const datum = naechsterSamstag(heute);
  return {
    schritt: 1,
    regelwerk: 'DSB',
    runde: null,
    typ: 'HALLE',
    name: namensvorschlag('Halle', datum),
    nameGeaendert: false,
    datum,
    ort: '',
    veranstalter: '',
    durchgaenge: 1,
    distanzen: 2,
    termine: [{ datum, uhrzeit: '09:00' }],
    meisterschaft: false,
    finale: false,
    rekorde: false,
    rekordebenen: [],
    international: false,
    schiessleitung: null,
    mannschaften: true,
    folgendesSportjahr: false,
    sportjahrGewaehlt: false,
    ebene: null,
    klassenFuer: null,
    klassen: [],
    mannschaftsregel: null,
    vereinsmannschaften: false,
    startgeld: null,
    qualiRinge: null,
    qualiAnzahl: null,
    einladung: '',
    bankverbindung: '',
    startkarte: '',
    meisterschaftUebernommen: false,
    scheiben: null,
    schuetzenJeScheibe: SCHUETZEN_JE_SCHEIBE,
    plaetzeJeKlasse: true,
    mindestzahl: MINDESTZAHL,
  };
}

/** Vorschläge aus 04 Nr. 63 und 11 L1, die Rechnung macht der Server. */
export const SCHUETZEN_JE_SCHEIBE = 4;
export const MINDESTZAHL = 3;

/** Anfrage für die Platzrechnung. Schlüssel ist die Stelle der Klasse in der Liste. */
export function platzAnfrage(e: Entwurf, gewichte: 'meldungen' | 'gleich' | null = null): PlatzAnfrage {
  return {
    scheiben: e.scheiben ?? null,
    schuetzenJeScheibe: e.schuetzenJeScheibe ?? SCHUETZEN_JE_SCHEIBE,
    durchgaenge: e.durchgaenge,
    klassen: e.klassen.map((k, i) => ({ k, i })).filter((x) => x.k.gewaehlt).map(({ k, i }) => ({
      schluessel: String(i),
      gewicht: gewichte === 'gleich' ? 1 : gewichte === 'meldungen' ? (k.meldungen ?? 0) : null,
      startgruppe: e.durchgaenge > 1 ? k.durchgang : null,
      plaetze: k.plaetze ?? null,
    })),
  };
}

/** Übernimmt einen Vorschlag des Servers, Schlüssel ist die Stelle der Klasse. */
export function plaetzeSetzen(e: Entwurf, vorschlag: Record<string, number>): Entwurf {
  return { ...e, klassen: e.klassen.map((k, i) => (String(i) in vorschlag ? { ...k, plaetze: vorschlag[String(i)] } : k)) };
}

/** „1 Klasse“, „2 Klassen“ */
export function anzahl(n: number, einzahl: string, mehrzahl: string): string {
  return `${n} ${n === 1 ? einzahl : mehrzahl}`;
}

/** Plätze in der Zusammenfassung. Verteilt heißt es nur, wenn wirklich Plätze bei den Klassen stehen (14 M22 Fund P9). */
export function plaetzeText(p: { gesamt: number | null; verteilt: number }, jeKlasse: boolean): string {
  const gesamt = p.gesamt ?? 0;
  const text = anzahl(gesamt, 'Platz', 'Plätze');
  if (!jeKlasse) return text;
  if (!p.verteilt) return `${text}, noch keiner auf die Klassen verteilt`;
  if (p.verteilt === gesamt) return `${text}, alle auf die Klassen verteilt`;
  return `${text}, ${p.verteilt > gesamt ? 'aber' : 'davon'} ${p.verteilt} auf die Klassen verteilt`;
}

/** Gibt es Meldungen aus der Vorlage, nach denen sich die Plätze verteilen lassen (04 Nr. 62)? */
export function meldungenBekannt(e: Entwurf): boolean {
  return e.klassen.some((k) => k.gewaehlt && (k.meldungen ?? 0) > 0);
}

/** Schritt 6 nur mit Mannschaften, Schritt 7 nur bei Meisterschaften. */
export function sichtbareSchritte(e: Entwurf): number[] {
  return SCHRITTE.map((s) => s.nummer).filter(
    (n) => (n !== 6 || e.mannschaften) && (n !== 7 || e.meisterschaft),
  );
}

export function naechsterSchritt(e: Entwurf): number {
  const s = sichtbareSchritte(e);
  return s[Math.min(s.indexOf(e.schritt) + 1, s.length - 1)];
}

export function vorherigerSchritt(e: Entwurf): number {
  const s = sichtbareSchritte(e);
  return s[Math.max(s.indexOf(e.schritt) - 1, 0)];
}

/** Neue Turnierart: Vorschläge aus Schritt 3 und 4 passend setzen. */
export function typWaehlen(e: Entwurf, t: TypVorschlag): Entwurf {
  return {
    ...e,
    typ: t.typ,
    runde: t.runde ?? null,
    distanzen: t.standardDistanzen,
    finale: t.finaleMoeglich ? e.finale : false,
    name: e.nameGeaendert ? e.name : namensvorschlag(t.bezeichnung, e.datum),
  };
}

/**
 * Anderes Regelwerk: Runde, Klassen, Mannschaftsregel und Sportjahr kommen neu vom Server.
 * Die Runde setzt danach typWaehlen.
 */
export function regelwerkWaehlen(e: Entwurf, regelwerk: Regelwerk): Entwurf {
  if (e.regelwerk === regelwerk) return e;
  return { ...e, regelwerk, runde: null, klassenFuer: null, klassen: [], mannschaftsregel: null,
    folgendesSportjahr: false, sportjahrGewaehlt: false };
}

/** Anzahl Durchgänge ändern, ohne eingetragene Termine zu verlieren. Neue Durchgänge beginnen am Turniertag. */
export function durchgaengeSetzen(e: Entwurf, anzahl: number): Entwurf {
  const termine = Array.from({ length: anzahl }, (_, i) => e.termine[i] ?? { datum: e.datum, uhrzeit: '' });
  const klassen = e.klassen.map((k) => (k.durchgang !== null && k.durchgang > anzahl ? { ...k, durchgang: null } : k));
  return { ...e, durchgaenge: anzahl, termine, klassen };
}

/** Neues Turnierdatum: Durchgänge, die am alten ersten Tag lagen, wandern mit. */
export function datumSetzen(e: Entwurf, datum: string): Entwurf {
  const termine = e.termine.map((t) => (!t.datum || t.datum === e.datum ? { ...t, datum } : t));
  return { ...e, datum, termine };
}

/**
 * Setzt die Klassen aus dem Katalog des Servers. Die Finalgröße je Klasse ist die Vorauswahl des Servers
 * (11 L2), ohne sie gilt finalgroesse für alle.
 */
export function klassenSetzen(e: Entwurf, schluessel: string, vorschlaege: KlassenVorschlag[], finalgroesse: number): Entwurf {
  return {
    ...e,
    klassenFuer: schluessel,
    klassen: vorschlaege.map((v) => {
      const vorauswahl = v.finalgroesse ?? finalgroesse;
      // Aus einer Vorlage: nur ihre Klassen gewählt, mit ihrer Finalgröße und Startgruppe (07 G1)
      const vg = e.klassenVorgabe?.find((k) => k.bogenklasse === (v.bogenklasse ?? v.bogenart)
        && k.altersgruppe === (v.altersgruppe ?? v.altersklasse) && k.geschlecht === v.geschlecht);
      if (!e.klassenVorgabe) return { vorschlag: v, gewaehlt: true, finalgroesse: vorauswahl, durchgang: null, plaetze: null, meldungen: null };
      // Hatte die Vorlage ein Finale, gilt ihre Größe auch als 0. Sonst gilt die Vorauswahl (11 L2 Punkt 6).
      const ausVorlage = !!vg && (!!e.vorgabeMitFinale || vg.finalgroesse > 0);
      return { vorschlag: v, gewaehlt: !!vg, finalgroesse: ausVorlage ? vg.finalgroesse : vorauswahl,
        durchgang: vg?.durchgang ?? null, plaetze: vg?.plaetze ?? null, meldungen: vg?.meldungen ?? null, mannschaftIn: vg?.mannschaftIn ?? null };
    }),
    klassenVorgabe: null,
    vorgabeMitFinale: null,
  };
}

/** Finalgröße je Klasse wieder auf die Vorauswahl des Servers setzen (11 L2 Punkt 9). */
export function finalVorauswahl(e: Entwurf, finalgroesse: number): Entwurf {
  return { ...e, klassen: e.klassen.map((k) => (k.sperre?.finale ? k : { ...k, finalgroesse: k.vorschlag.finalgroesse ?? finalgroesse })) };
}

/** Allen Klassen ein Finale geben, Klassen ohne Finale bekommen die übliche Größe (11 L2 Punkt 9). */
export function alleMitFinale(e: Entwurf, finalgroesse: number): Entwurf {
  return { ...e, klassen: e.klassen.map((k) => (k.finalgroesse > 0 || k.sperre?.finale ? k : { ...k, finalgroesse })) };
}

/**
 * Einstellungen eines angelegten Turniers als Entwurf (14 M3). Anders als bei einer Vorlage bleiben Datum und Sportjahr,
 * wie sie sind, und das Sportjahr gilt als selbst gewählt, damit der Vorschlag es nicht überschreibt.
 */
export function entwurfAusTurnier(s: Einstellungen): Entwurf {
  const e = vorbelegungUebernehmen(neuerEntwurf(), s.vorbelegung);
  return { ...e, folgendesSportjahr: s.folgendesSportjahr, sportjahrGewaehlt: true, vorlage: null, vorlageName: null, vorjahr: null,
    mindestzahl: s.vorbelegung.plaetze?.mindestzahlKlasse ?? null };
}

/** Hängt die Sperren des Servers an die geladenen Klassen (14 M3). */
export function sperrenSetzen(e: Entwurf, sperren: KlasseSperre[]): Entwurf {
  return { ...e, klassen: e.klassen.map((k) => ({ ...k, sperre: sperren.find((s) => s.bogenklasse === (k.vorschlag.bogenklasse ?? k.vorschlag.bogenart)
    && s.altersgruppe === (k.vorschlag.altersgruppe ?? k.vorschlag.altersklasse) && s.geschlecht === k.vorschlag.geschlecht) })) };
}

export function klassenSchluessel(e: Entwurf): string {
  return `${e.regelwerk}|${e.runde ?? e.typ}|${e.meisterschaft}`;
}

/** Fehler, die vor dem Weiter direkt angezeigt werden. Alle anderen Prüfungen macht der Server. */
export function fehlerImSchritt(e: Entwurf): string[] {
  const f: string[] = [];
  if (e.schritt === 2) {
    if (!e.name.trim()) f.push('Wie soll das Turnier heißen?');
    if (!e.datum) f.push('An welchem Tag findet das Turnier statt?');
  }
  if (e.schritt === 3 && e.termine.some((t) => t.datum && t.datum < e.datum)) {
    f.push('Eine Startgruppe liegt vor dem ersten Turniertag.');
  }
  if (e.schritt === 4 && e.meisterschaft && !e.ebene) {
    f.push('Auf welcher Ebene wird die Meisterschaft geschossen?');
  }
  if (e.schritt === 4 && e.rekorde && !(e.rekordebenen ?? []).length) {
    f.push('Welche Rekorde zählen hier?');
  }
  if (e.schritt === 5 && !e.klassen.some((k) => k.gewaehlt)) {
    f.push('Bitte mindestens eine Klasse auswählen.');
  }
  return f;
}

export function nurMannschaft(e: Entwurf): boolean {
  return e.mannschaften && !!e.nurMannschaften;
}

/** Schlüssel einer Klasse als Mannschaftsklasse, wie ihn der Server schreibt (14 M11). */
export function eigenerSchluessel(k: { altersgruppe?: string; geschlecht: string }): string {
  return `${k.altersgruppe}|${k.geschlecht}`;
}

export function gruppenAnfrage(e: Entwurf): GruppenAnfrage {
  return {
    regelwerk: e.regelwerk, runde: e.runde, meisterschaft: e.meisterschaft, mannschaftsregel: e.mannschaftsregel,
    klassen: e.klassen.filter((k) => k.gewaehlt).map((k) => ({
      bogenklasse: k.vorschlag.bogenklasse, altersgruppe: k.vorschlag.altersgruppe, geschlecht: k.vorschlag.geschlecht,
      mannschaftIn: k.mannschaftIn ?? null,
    })),
  };
}

/**
 * Eine Klasse in die Mannschaft einer anderen setzen. Die gewählte Klasse muss selbst Mannschaften bilden, und wer bisher
 * bei der umgesetzten mitschoss, bleibt für sich. So entstehen keine Ketten.
 */
export function mannschaftWaehlen(klassen: KlassenWahl[], wer: { bogenklasse?: string; altersgruppe?: string; geschlecht: string },
                                  ziel: string): KlassenWahl[] {
  const eigener = eigenerSchluessel(wer);
  return klassen.map((k) => {
    if (k.vorschlag.bogenklasse !== wer.bogenklasse) return k;
    const s = eigenerSchluessel(k.vorschlag);
    if (s === eigener) return { ...k, mannschaftIn: ziel };
    if (ziel !== eigener && (s === ziel || k.mannschaftIn === eigener)) return { ...k, mannschaftIn: s };
    return k;
  });
}

export function anfrage(e: Entwurf): AnlageAnfrage {
  return {
    name: e.name.trim(),
    typ: e.typ,
    regelwerk: e.regelwerk,
    runde: e.runde,
    datum: e.datum,
    ort: e.ort,
    veranstalter: e.veranstalter,
    logo: e.logo ?? null,
    durchgaenge: e.durchgaenge,
    distanzen: e.distanzen,
    termine: e.termine.slice(0, e.durchgaenge).map((t) => ({ datum: t.datum || e.datum, uhrzeit: t.uhrzeit || null })),
    meisterschaft: e.meisterschaft,
    finale: e.finale,
    rekorde: e.rekorde,
    rekordebenen: e.rekorde ? (e.rekordebenen ?? []).map((r) => ({ ...r, gebiet: r.gebiet?.trim() || null })) : [],
    international: !!e.international,
    schiessleitung: e.schiessleitung ?? null,
    mannschaften: e.mannschaften,
    nurMannschaften: e.mannschaften && !!e.nurMannschaften,
    folgendesSportjahr: e.meisterschaft && !!e.ebene && !!e.folgendesSportjahr,
    ebene: e.meisterschaft ? (e.ebene ?? null) : null,
    klassen: e.klassen
      .filter((k) => k.gewaehlt)
      .map((k) => ({
        bogenart: k.vorschlag.bogenart,
        altersklasse: k.vorschlag.altersklasse,
        geschlecht: k.vorschlag.geschlecht,
        finalgroesse: e.finale && !nurMannschaft(e) ? k.finalgroesse : 0,
        durchgang: e.durchgaenge > 1 ? k.durchgang : null,
        plaetze: e.scheiben && e.plaetzeJeKlasse ? (k.plaetze ?? null) : null,
        mannschaftIn: e.mannschaften ? (k.mannschaftIn ?? undefined) : undefined,
      })),
    scheiben: e.scheiben ?? null,
    schuetzenJeScheibe: e.schuetzenJeScheibe ?? SCHUETZEN_JE_SCHEIBE,
    plaetzeJeKlasse: !!e.scheiben && !!e.plaetzeJeKlasse,
    mindestzahlKlasse: e.mindestzahl ?? null,
    mannschaftsregel: e.mannschaften ? e.mannschaftsregel : null,
    vereinsmannschaften: e.mannschaften && e.vereinsmannschaften,
    meisterschaftsdaten: e.meisterschaft
      ? {
          startgeld: e.startgeld,
          qualiRinge: e.qualiRinge,
          qualiAnzahl: e.qualiAnzahl,
          einladung: e.einladung,
          bankverbindung: e.bankverbindung,
          startkarte: e.startkarte,
          startgeldMannschaft: e.mannschaften ? (e.startgeldMannschaft ?? undefined) : undefined,
        }
      : null,
    vorlage: e.vorlage ?? null,
    vorjahr: e.vorjahr ?? null,
  };
}

export function entwurfLaden(): Entwurf | null {
  try {
    const roh = localStorage.getItem(SPEICHER_SCHLUESSEL);
    if (!roh) return null;
    const e = { ...neuerEntwurf(), ...(JSON.parse(roh) as Partial<Entwurf>) };
    // Entwürfe aus einer älteren Version hatten nur Startzeiten
    if (e.termine.length !== e.durchgaenge) return durchgaengeSetzen({ ...e, termine: [] }, e.durchgaenge);
    return { ...e, klassen: e.klassen.map((k) => ({ ...k, durchgang: k.durchgang ?? null })) };
  } catch {
    return null;
  }
}

export function entwurfMerken(e: Entwurf): void {
  localStorage.setItem(SPEICHER_SCHLUESSEL, JSON.stringify(e));
}

export function entwurfVerwerfen(): void {
  localStorage.removeItem(SPEICHER_SCHLUESSEL);
}

/** Eine Rekordebene an- oder abwählen (07 F2). Ob ein Gebiet nötig ist, prüft der Server. */
export function rekordebeneWaehlen(e: Entwurf, ebene: string, an: boolean): Entwurf {
  const liste = (e.rekordebenen ?? []).filter((r) => r.ebene !== ebene);
  if (an) liste.push({ ebene, gebiet: null, gleichstand: false });
  return { ...e, rekordebenen: liste };
}

/** Gebiet oder Gleichstand einer gewählten Rekordebene ändern. */
export function rekordebeneSetzen(e: Entwurf, ebene: string, neu: Partial<RekordWahl>): Entwurf {
  return { ...e, rekordebenen: (e.rekordebenen ?? []).map((r) => (r.ebene === ebene ? { ...r, ...neu } : r)) };
}

/**
 * Füllt den Entwurf aus einer Vorlage oder dem Turnier des Vorjahres (07 G1). Die Klassen werden gewählt, sobald
 * Schritt 5 sie vom Server lädt. Der Name gilt als selbst gewählt, damit eine andere Runde ihn nicht überschreibt.
 */
export function vorbelegungUebernehmen(e: Entwurf, v: Vorbelegung): Entwurf {
  const datum = v.datum ?? e.datum;
  return {
    ...e,
    schritt: 2,
    regelwerk: v.regelwerk,
    runde: v.runde,
    typ: v.typ,
    name: v.name || e.name,
    nameGeaendert: true,
    datum,
    ort: v.ort ?? '',
    veranstalter: v.veranstalter ?? '',
    logo: v.logo ?? null,
    durchgaenge: v.durchgaenge,
    distanzen: v.distanzen,
    termine: v.termine.map((t) => ({ datum: t.datum, uhrzeit: t.uhrzeit?.slice(0, 5) ?? '' })),
    meisterschaft: v.meisterschaft,
    finale: v.finale,
    rekorde: v.rekorde,
    rekordebenen: v.rekordebenen ?? [],
    international: v.international,
    schiessleitung: v.schiessleitung ?? null,
    mannschaften: v.mannschaften,
    nurMannschaften: v.nurMannschaften ?? false,
    folgendesSportjahr: false,
    sportjahrGewaehlt: false,
    ebene: v.ebene,
    klassenFuer: null,
    klassen: [],
    klassenVorgabe: v.klassen,
    vorgabeMitFinale: v.finale,
    scheiben: v.plaetze?.scheiben ?? null,
    schuetzenJeScheibe: v.plaetze?.schuetzenJeScheibe ?? SCHUETZEN_JE_SCHEIBE,
    plaetzeJeKlasse: v.plaetze?.plaetzeJeKlasse ?? true,
    mindestzahl: v.plaetze ? (v.plaetze.mindestzahlKlasse ?? null) : MINDESTZAHL,
    mannschaftsregel: v.mannschaftsregel,
    vereinsmannschaften: v.vereinsmannschaften,
    startgeld: v.startgeld,
    startgeldMannschaft: v.startgeldMannschaft ?? null,
    qualiRinge: v.qualiRinge,
    qualiAnzahl: v.qualiAnzahl,
    einladung: v.einladung ?? '',
    bankverbindung: v.bankverbindung ?? '',
    startkarte: v.startkarte ?? '',
    meisterschaftUebernommen: true,
    vorlage: v.vorlage,
    vorlageName: v.quelleName,
    vorjahr: v.vorjahr,
  };
}
