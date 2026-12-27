import { KlassenVorschlag, TypVorschlag } from '../../api/turnier-api';
import { Vorbelegung } from '../../api/vorlage-api';
import {
  anfrage,
  anzahl,
  plaetzeText,
  entwurfAusTurnier,
  sperrenSetzen,
  datumSetzen,
  durchgaengeSetzen,
  fehlerImSchritt,
  klassenSchluessel,
  alleMitFinale,
  finalVorauswahl,
  klassenSetzen,
  KlassenWahl,
  mannschaftWaehlen,
  meldungenBekannt,
  platzAnfrage,
  plaetzeSetzen,
  naechsterSamstag,
  naechsterSchritt,
  neuerEntwurf,
  regelwerkWaehlen,
  rekordebeneSetzen,
  rekordebeneWaehlen,
  sichtbareSchritte,
  typWaehlen,
  vorherigerSchritt,
  vorbelegungUebernehmen,
} from './entwurf';
import { gemeinsame } from './mannschaftsgruppen';

const FELD: TypVorschlag = {
  typ: 'FELD', bezeichnung: 'Feld', standardDistanzen: 2, maxDistanzen: 2, pfeileProDistanz: 36,
  maxScheiben: 80, zaehler1: '6er', zaehler2: '5er', finaleMoeglich: false, maxDurchgaenge: 6,
};

const RECURVE_HERREN: KlassenVorschlag = {
  bogenart: 'RECURVE', bogenartBezeichnung: 'Recurve', altersklasse: 'HERREN', geschlecht: 'MAENNLICH',
  bezeichnung: 'Recurve Herren', spoZiffer: '6.20.10',
};

const HEUTE = new Date(2026, 10, 29); // Sonntag, 29.11.2026

describe('Wizard 1 Entwurf', () => {
  it('schlägt den nächsten Samstag vor', () => {
    expect(naechsterSamstag(HEUTE)).toBe('2026-12-05');
    expect(naechsterSamstag(new Date(2026, 11, 5))).toBe('2026-12-12');
  });

  it('wer nur Weiter klickt, bekommt ein gültiges Vereinsturnier', () => {
    const e = neuerEntwurf(HEUTE);
    expect(e.typ).toBe('HALLE');
    expect(e.name).toBe('Vereinsturnier Halle 2026');
    expect(e.mannschaften).toBe(true);
    expect(e.meisterschaft || e.finale || e.rekorde).toBe(false);
    expect(fehlerImSchritt({ ...e, schritt: 2 })).toEqual([]);
  });

  it('blendet Mannschaften und Meisterschaft nach Bedarf aus', () => {
    const e = neuerEntwurf(HEUTE);
    expect(sichtbareSchritte(e)).toEqual([1, 2, 3, 4, 5, 6, 8]);
    expect(sichtbareSchritte({ ...e, mannschaften: false, meisterschaft: true })).toEqual([1, 2, 3, 4, 5, 7, 8]);
  });

  it('überspringt ausgeblendete Schritte in beide Richtungen', () => {
    const e = { ...neuerEntwurf(HEUTE), mannschaften: false, schritt: 5 };
    expect(naechsterSchritt(e)).toBe(8);
    expect(vorherigerSchritt({ ...e, schritt: 8 })).toBe(5);
    expect(vorherigerSchritt({ ...e, schritt: 1 })).toBe(1);
  });

  it('Feld setzt das Finale zurück und passt den Namen an', () => {
    const e = typWaehlen({ ...neuerEntwurf(HEUTE), finale: true }, FELD);
    expect(e.finale).toBe(false);
    expect(e.name).toBe('Vereinsturnier Feld 2026');
    const eigenerName = typWaehlen({ ...neuerEntwurf(HEUTE), name: 'Pokalschießen', nameGeaendert: true }, FELD);
    expect(eigenerName.name).toBe('Pokalschießen');
  });

  it('behält Termine beim Ändern der Durchgänge, neue beginnen am Turniertag', () => {
    const e = durchgaengeSetzen(neuerEntwurf(HEUTE), 3);
    expect(e.termine).toEqual([
      { datum: '2026-12-05', uhrzeit: '09:00' },
      { datum: '2026-12-05', uhrzeit: '' },
      { datum: '2026-12-05', uhrzeit: '' },
    ]);
    expect(durchgaengeSetzen(e, 1).termine).toEqual([{ datum: '2026-12-05', uhrzeit: '09:00' }]);
  });

  it('Meisterschaft über mehrere Tage: Durchgänge am ersten Tag wandern mit, spätere bleiben', () => {
    let e = durchgaengeSetzen(neuerEntwurf(HEUTE), 2);
    e = { ...e, termine: [e.termine[0], { datum: '2026-12-06', uhrzeit: '10:00' }] };
    e = datumSetzen(e, '2026-12-04');
    expect(e.termine.map((t) => t.datum)).toEqual(['2026-12-04', '2026-12-06']);
    expect(fehlerImSchritt({ ...e, schritt: 3, termine: [{ datum: '2026-12-01', uhrzeit: '' }, e.termine[1]] }))
      .toEqual(['Eine Startgruppe liegt vor dem ersten Turniertag.']);
  });

  it('Klassen mit festem Durchgang fallen auf frei zurück, wenn es den Durchgang nicht mehr gibt', () => {
    let e = klassenSetzen(durchgaengeSetzen(neuerEntwurf(HEUTE), 3), 'HALLE|false', [RECURVE_HERREN], 8);
    e = { ...e, klassen: [{ ...e.klassen[0], durchgang: 3 }] };
    expect(anfrage(e).klassen[0].durchgang).toBe(3);
    expect(durchgaengeSetzen(e, 2).klassen[0].durchgang).toBeNull();
  });

  it('meldet fehlende Pflichtangaben als Frage', () => {
    const e = { ...neuerEntwurf(HEUTE), schritt: 2, name: ' ', datum: '' };
    expect(fehlerImSchritt(e)).toEqual(['Wie soll das Turnier heißen?', 'An welchem Tag findet das Turnier statt?']);
    const ohneKlassen = klassenSetzen({ ...neuerEntwurf(HEUTE), schritt: 5 }, 'HALLE|false', [RECURVE_HERREN], 8);
    ohneKlassen.klassen[0].gewaehlt = false;
    expect(fehlerImSchritt(ohneKlassen)).toEqual(['Bitte mindestens eine Klasse auswählen.']);
  });

  it('baut die Anfrage nur mit dem, was eingeschaltet ist', () => {
    let e = klassenSetzen(neuerEntwurf(HEUTE), 'HALLE|false', [RECURVE_HERREN], 16);
    e = { ...e, mannschaften: false, mannschaftsregel: 'APOLLON', startgeld: 10 };
    const a = anfrage(e);
    expect(a.termine).toEqual([{ datum: '2026-12-05', uhrzeit: '09:00' }]);
    expect(a.klassen).toEqual([{ bogenart: 'RECURVE', altersklasse: 'HERREN', geschlecht: 'MAENNLICH', finalgroesse: 0, durchgang: null, plaetze: null }]);
    expect(a.mannschaftsregel).toBeNull();
    expect(a.meisterschaftsdaten).toBeNull();

    const mitFinale = anfrage({ ...e, finale: true, meisterschaft: true });
    expect(mitFinale.klassen[0].finalgroesse).toBe(16);
    expect(mitFinale.meisterschaftsdaten?.startgeld).toBe(10);
  });

  it('verlangt bei Meisterschaft die Ebene und schickt sie nur dann mit', () => {
    const e = { ...neuerEntwurf(new Date(2026, 10, 15)), schritt: 4, meisterschaft: true };
    expect(fehlerImSchritt(e)).toEqual(['Auf welcher Ebene wird die Meisterschaft geschossen?']);
    expect(fehlerImSchritt({ ...e, ebene: 'KREIS' })).toEqual([]);
    expect(anfrage({ ...e, ebene: 'KREIS', folgendesSportjahr: true }).ebene).toBe('KREIS');
    expect(anfrage({ ...e, ebene: 'KREIS', meisterschaft: false, folgendesSportjahr: true })).toMatchObject({ ebene: null, folgendesSportjahr: false });
  });

  it('schlägt DSB vor und verwirft beim Wechsel des Regelwerks Runde und Klassen (07 B7)', () => {
    const e = klassenSetzen(neuerEntwurf(HEUTE), 'DSB|HALLE|false', [RECURVE_HERREN], 16);
    expect(e.regelwerk).toBe('DSB');
    expect(regelwerkWaehlen(e, 'DSB')).toBe(e);
    const ifaa = regelwerkWaehlen({ ...e, runde: 'HALLE', mannschaftsregel: 'APOLLON' }, 'IFAA');
    expect(ifaa).toMatchObject({ regelwerk: 'IFAA', runde: null, klassen: [], klassenFuer: null, mannschaftsregel: null });
    const flint: TypVorschlag = { ...FELD, typ: 'HALLE', bezeichnung: 'Flint', regelwerk: 'IFAA', runde: 'FLINT' };
    const mitRunde = typWaehlen(ifaa, flint);
    expect(mitRunde.runde).toBe('FLINT');
    expect(klassenSchluessel(mitRunde)).toBe('IFAA|FLINT|false');
    expect(anfrage(mitRunde)).toMatchObject({ regelwerk: 'IFAA', runde: 'FLINT', typ: 'HALLE' });
  });

  it('fragt bei Rekorden, welche zählen, und schickt sie mit (07 F2)', () => {
    let e = { ...neuerEntwurf(new Date(2027, 0, 4)), schritt: 4, rekorde: true };
    expect(fehlerImSchritt(e)).toContain('Welche Rekorde zählen hier?');
    e = rekordebeneWaehlen(e, 'LAND', true);
    e = rekordebeneSetzen(e, 'LAND', { gebiet: ' Westfalen ', gleichstand: true });
    expect(fehlerImSchritt(e)).toEqual([]);
    expect(anfrage(e).rekordebenen).toEqual([{ ebene: 'LAND', gebiet: 'Westfalen', gleichstand: true }]);
    expect(anfrage({ ...e, rekorde: false }).rekordebenen).toEqual([]);
    expect(rekordebeneWaehlen(e, 'LAND', false).rekordebenen).toEqual([]);
  });

  it('setzt eine Klasse in die Mannschaft einer anderen, ohne Ketten zu bilden (14 M11)', () => {
    const k = (altersgruppe: string, mannschaftIn: string | null): KlassenWahl => ({
      vorschlag: { ...RECURVE_HERREN, bogenklasse: 'RECURVE', altersgruppe }, gewaehlt: true, finalgroesse: 0, durchgang: null, mannschaftIn });
    const m = 'MAENNLICH';
    const klassen = [k('HERREN', 'HERREN|' + m), k('MASTER', 'MASTER|' + m), k('SENIOREN', 'MASTER|' + m)];
    const wer = { bogenklasse: 'RECURVE', altersgruppe: 'MASTER', geschlecht: m };
    // Master zu Herren: Senioren schossen bei Master mit und bleiben nun für sich
    expect(mannschaftWaehlen(klassen, wer, 'HERREN|' + m).map((x) => x.mannschaftIn)).toEqual(['HERREN|' + m, 'HERREN|' + m, 'SENIOREN|' + m]);
    expect(mannschaftWaehlen(klassen, wer, 'MASTER|' + m).map((x) => x.mannschaftIn)).toEqual(['HERREN|' + m, 'MASTER|' + m, 'MASTER|' + m]);
    const e = { ...neuerEntwurf(HEUTE), mannschaften: true, klassen };
    expect(anfrage(e).klassen[2].mannschaftIn).toBe('MASTER|' + m);
    expect(anfrage({ ...e, mannschaften: false }).klassen[2].mannschaftIn).toBeUndefined();
    expect(gemeinsame([
      { bogenklasse: 'RECURVE', altersgruppe: 'HERREN', geschlecht: m, name: 'Recurve Herren', mannschaftIn: 'HERREN|' + m, wahl: [], hinweis: null },
      { bogenklasse: 'RECURVE', altersgruppe: 'JUNIOREN', geschlecht: m, name: 'Recurve Junioren', mannschaftIn: 'HERREN|' + m, wahl: [], hinweis: null },
      { bogenklasse: 'COMPOUND', altersgruppe: 'HERREN', geschlecht: m, name: 'Compound Herren', mannschaftIn: 'HERREN|' + m, wahl: [], hinweis: null },
    ])).toEqual([{ name: 'Recurve Herren', mitglieder: ['Recurve Herren', 'Recurve Junioren'] }]);
  });

  it('übernimmt eine Vorlage, wählt nur ihre Klassen und schickt sie beim Anlegen mit (07 G1)', () => {
    const v: Vorbelegung = {
      quelle: 'turnier:5', quelleName: 'Kreismeisterschaft Halle 2026', regelwerk: 'DSB', runde: 'HALLE', typ: 'HALLE',
      name: 'Kreismeisterschaft Halle 2027', datum: '2027-01-16', ort: 'Hamm', veranstalter: null, durchgaenge: 2,
      distanzen: 2, termine: [{ datum: '2027-01-16', uhrzeit: '09:00:00' }, { datum: '2027-01-17', uhrzeit: null }],
      meisterschaft: true, finale: false, rekorde: false, mannschaften: true, ebene: 'KREIS', international: false,
      klassen: [{ bogenklasse: 'RECURVE', altersgruppe: 'HERREN', geschlecht: 'MAENNLICH', finalgroesse: 0, durchgang: 2 }],
      mannschaftsregel: 'SPO', vereinsmannschaften: false, startgeld: 10, qualiRinge: 500, qualiAnzahl: null,
      einladung: 'Willkommen', bankverbindung: null, startkarte: null, rekordebenen: [], hinweise: [],
      vorlage: { art: 'apollon-turniervorlage' }, vorjahr: 5,
    };
    let e = vorbelegungUebernehmen(neuerEntwurf(HEUTE), v);
    expect(e.schritt).toBe(2);
    expect(e.termine).toEqual([{ datum: '2027-01-16', uhrzeit: '09:00' }, { datum: '2027-01-17', uhrzeit: '' }]);
    expect(typWaehlen(e, FELD).name).toBe('Kreismeisterschaft Halle 2027');
    const damen: KlassenVorschlag = { ...RECURVE_HERREN, geschlecht: 'WEIBLICH', bezeichnung: 'Recurve Damen' };
    e = klassenSetzen(e, klassenSchluessel(e), [RECURVE_HERREN, damen], 32);
    expect(e.klassen.map((k) => [k.gewaehlt, k.durchgang])).toEqual([[true, 2], [false, null]]);
    expect(e.klassenVorgabe).toBeNull();
    const a = anfrage(e);
    expect(a.vorjahr).toBe(5);
    expect(a.vorlage).toEqual({ art: 'apollon-turniervorlage' });
    expect(a.klassen).toHaveLength(1);
    expect(a.schiessleitung).toBeNull();
  });

  it('schickt die Seite der Schießleitung mit und übernimmt sie aus der Vorlage (09 K6)', () => {
    const e = neuerEntwurf(HEUTE);
    expect(anfrage(e).schiessleitung).toBeNull();
    expect(anfrage({ ...e, schiessleitung: 'RECHTS' }).schiessleitung).toBe('RECHTS');
    const v = { termine: [], klassen: [], rekordebenen: [], hinweise: [], schiessleitung: 'KEINE' } as unknown as Vorbelegung;
    expect(vorbelegungUebernehmen(e, v).schiessleitung).toBe('KEINE');
  });
  it('behält „kein Finale“ aus einer Vorlage mit Finale (11 L2 Punkt 6)', () => {
    const v = {
      regelwerk: 'DSB', runde: 'HALLE', typ: 'HALLE', name: 'Vereinsturnier', datum: '2027-01-16', durchgaenge: 1,
      distanzen: 2, termine: [], meisterschaft: false, finale: true, rekorde: false, mannschaften: false,
      klassen: [
        { bogenklasse: 'RECURVE', altersgruppe: 'HERREN', geschlecht: 'MAENNLICH', finalgroesse: 0, durchgang: null },
        { bogenklasse: 'RECURVE', altersgruppe: 'HERREN', geschlecht: 'WEIBLICH', finalgroesse: 8, durchgang: null },
      ],
      rekordebenen: [], hinweise: [],
    } as unknown as Vorbelegung;
    const damen: KlassenVorschlag = { ...RECURVE_HERREN, geschlecht: 'WEIBLICH', bezeichnung: 'Recurve Damen' };
    let e = vorbelegungUebernehmen(neuerEntwurf(HEUTE), v);
    e = klassenSetzen(e, klassenSchluessel(e), [{ ...RECURVE_HERREN, finalgroesse: 16 }, { ...damen, finalgroesse: 8 }], 16);
    expect(e.klassen.map((k) => [k.gewaehlt, k.finalgroesse])).toEqual([[true, 0], [true, 8]]);
    expect(anfrage(e).klassen.map((k) => k.finalgroesse)).toEqual([0, 8]);
  });

  it('nimmt die Vorauswahl je Klasse, wenn die Vorlage kein Finale hatte (11 L2 Punkt 6)', () => {
    const v = {
      regelwerk: 'DSB', runde: 'HALLE', typ: 'HALLE', name: 'Vereinsturnier', datum: '2027-01-16', durchgaenge: 1,
      distanzen: 2, termine: [], meisterschaft: false, finale: false, rekorde: false, mannschaften: false,
      klassen: [{ bogenklasse: 'RECURVE', altersgruppe: 'HERREN', geschlecht: 'MAENNLICH', finalgroesse: 0, durchgang: null }],
      rekordebenen: [], hinweise: [],
    } as unknown as Vorbelegung;
    let e = { ...vorbelegungUebernehmen(neuerEntwurf(HEUTE), v), finale: true };
    e = klassenSetzen(e, klassenSchluessel(e), [{ ...RECURVE_HERREN, finalgroesse: 16 }], 32);
    expect(e.klassen.map((k) => k.finalgroesse)).toEqual([16]);
  });

  it('übernimmt die Vorauswahl des Servers je Klasse (11 L2)', () => {
    const schueler: KlassenVorschlag = { ...RECURVE_HERREN, altersklasse: 'SCHUELER_A', bezeichnung: 'Recurve Schüler A', finalgroesse: 0 };
    let e = { ...neuerEntwurf(HEUTE), finale: true };
    e = klassenSetzen(e, klassenSchluessel(e), [{ ...RECURVE_HERREN, finalgroesse: 16 }, schueler], 32);
    expect(e.klassen.map((k) => k.finalgroesse)).toEqual([16, 0]);
    // Schüler A von Hand auf 8
    e = { ...e, klassen: e.klassen.map((k, i) => (i === 1 ? { ...k, finalgroesse: 8 } : k)) };
    expect(anfrage(e).klassen.map((k) => k.finalgroesse)).toEqual([16, 8]);
  });

  it("stellt die Vorauswahl wieder her und gibt allen Klassen ein Finale (11 L2 Punkt 9)", () => {
    const schueler: KlassenVorschlag = { ...RECURVE_HERREN, altersklasse: "SCHUELER_A", bezeichnung: "Recurve Schüler A", finalgroesse: 0 };
    let e = klassenSetzen({ ...neuerEntwurf(HEUTE), finale: true }, "x", [{ ...RECURVE_HERREN, finalgroesse: 16 }, schueler], 32);
    e = alleMitFinale(e, 32);
    expect(e.klassen.map((k) => k.finalgroesse)).toEqual([16, 32]);
    e = finalVorauswahl(e, 32);
    expect(e.klassen.map((k) => k.finalgroesse)).toEqual([16, 0]);
  });

  it("schickt Scheiben und Plätze nur mit Scheibenzahl und Verteilung (11 L1)", () => {
    const damen: KlassenVorschlag = { ...RECURVE_HERREN, geschlecht: "WEIBLICH", bezeichnung: "Recurve Damen" };
    let e = klassenSetzen({ ...neuerEntwurf(HEUTE), durchgaenge: 2 }, "x", [RECURVE_HERREN, damen], 32);
    expect(e.plaetzeJeKlasse).toBe(true);
    expect(e.mindestzahl).toBe(3);
    expect(anfrage(e).scheiben).toBeNull();
    expect(anfrage(e).plaetzeJeKlasse).toBe(false);
    e = { ...e, scheiben: 20, klassen: e.klassen.map((k, i) => ({ ...k, durchgang: i === 0 ? 1 : null })) };
    const p = platzAnfrage(e, "gleich");
    expect(p).toEqual({ scheiben: 20, schuetzenJeScheibe: 4, durchgaenge: 2, klassen: [
      { schluessel: "0", gewicht: 1, startgruppe: 1, plaetze: null }, { schluessel: "1", gewicht: 1, startgruppe: null, plaetze: null }] });
    e = plaetzeSetzen(e, { "0": 80, "1": 80 });
    const a = anfrage(e);
    expect(a.scheiben).toBe(20);
    expect(a.plaetzeJeKlasse).toBe(true);
    expect(a.mindestzahlKlasse).toBe(3);
    expect(a.klassen.map((k) => k.plaetze)).toEqual([80, 80]);
    expect(anfrage({ ...e, plaetzeJeKlasse: false }).klassen.map((k) => k.plaetze)).toEqual([null, null]);
  });

  it("übernimmt Scheiben, Plätze und Meldungen aus der Vorlage, alte Vorlagen mit Vorschlag (11 L1)", () => {
    const basis = { regelwerk: "DSB", runde: "HALLE", typ: "HALLE", name: "X", datum: "2027-01-16", durchgaenge: 1,
      distanzen: 2, termine: [], meisterschaft: true, finale: false, rekorde: false, mannschaften: false, rekordebenen: [], hinweise: [] };
    const neu = { ...basis, plaetze: { scheiben: 20, schuetzenJeScheibe: 3, plaetzeJeKlasse: false, mindestzahlKlasse: null },
      klassen: [{ bogenklasse: "RECURVE", altersgruppe: "HERREN", geschlecht: "MAENNLICH", finalgroesse: 0, durchgang: null, plaetze: 12, meldungen: 9 }],
    } as unknown as Vorbelegung;
    let e = vorbelegungUebernehmen(neuerEntwurf(HEUTE), neu);
    expect([e.scheiben, e.schuetzenJeScheibe, e.plaetzeJeKlasse, e.mindestzahl]).toEqual([20, 3, false, null]);
    e = klassenSetzen(e, "x", [RECURVE_HERREN], 32);
    expect([e.klassen[0].plaetze, e.klassen[0].meldungen]).toEqual([12, 9]);
    expect(meldungenBekannt(e)).toBe(true);
    const alt = { ...basis, klassen: [{ bogenklasse: "RECURVE", altersgruppe: "HERREN", geschlecht: "MAENNLICH", finalgroesse: 0, durchgang: null }] } as unknown as Vorbelegung;
    e = vorbelegungUebernehmen(neuerEntwurf(HEUTE), alt);
    expect([e.scheiben, e.schuetzenJeScheibe, e.plaetzeJeKlasse, e.mindestzahl]).toEqual([null, 4, true, 3]);
    e = klassenSetzen(e, "x", [RECURVE_HERREN], 32);
    expect([e.klassen[0].plaetze, e.klassen[0].meldungen]).toEqual([null, null]);
    expect(meldungenBekannt(e)).toBe(false);
  });
});

describe('Turnier ändern (14 M3)', () => {
  const vorbelegung = {
    quelle: 'turnier:5', quelleName: 'Halle', regelwerk: 'DSB', runde: 'HALLE', typ: 'HALLE', name: 'Halle', datum: '2026-11-07', ort: null,
    veranstalter: null, durchgaenge: 1, distanzen: 2, termine: [{ datum: '2026-11-07', uhrzeit: '10:00:00' }], meisterschaft: true, ebene: 'KREIS',
    finale: true, rekorde: false, international: false, mannschaften: true, mannschaftsregel: 'SPO', vereinsmannschaften: false, klassen: [],
    startgeld: null, qualiRinge: null, qualiAnzahl: null, einladung: null, bankverbindung: null, startkarte: null, vorlage: { a: 1 }, vorjahr: 5,
  } as never;
  const sperre = { bogenklasse: 'RECURVE', altersgruppe: 'HERREN', geschlecht: 'MAENNLICH', entfernen: 'belegt', finale: 'erstellt', startgruppe: null };

  it('behält Sportjahr und Mindestzahl und schickt keine Vorlage', () => {
    const e = entwurfAusTurnier({ version: 3, vorbelegung, folgendesSportjahr: true, sperren: {}, klassen: [], letzteStartgruppe: null, abgeschlossen: false });
    const a = anfrage(e);
    expect(a.folgendesSportjahr).toBe(true);
    expect(e.sportjahrGewaehlt).toBe(true);
    expect(a.mindestzahlKlasse).toBeNull();
    expect(a.vorlage).toBeNull();
    expect(a.termine).toEqual([{ datum: '2026-11-07', uhrzeit: '10:00' }]);
  });

  it('lässt gesperrte Finalgrößen beim Vorschlag für alle stehen', () => {
    const k = (altersklasse: string) => ({ gewaehlt: true, finalgroesse: 0, durchgang: null,
      vorschlag: { bogenart: 'RECURVE', altersklasse, geschlecht: 'MAENNLICH' } as never });
    const e = sperrenSetzen({ ...neuerEntwurf(), klassen: [k('HERREN'), k('MASTER')] }, [sperre]);
    expect(alleMitFinale(e, 16).klassen.map((x) => x.finalgroesse)).toEqual([0, 16]);
  });
});

/** 14 M22 Fund P9 und „1 Klassen“ */
describe('Zusammenfassung', () => {
  it('sagt nur, was verteilt ist', () => {
    expect(plaetzeText({ gesamt: 48, verteilt: 0 }, true)).toBe('48 Plätze, noch keiner auf die Klassen verteilt');
    expect(plaetzeText({ gesamt: 48, verteilt: 30 }, true)).toBe('48 Plätze, davon 30 auf die Klassen verteilt');
    expect(plaetzeText({ gesamt: 48, verteilt: 48 }, true)).toBe('48 Plätze, alle auf die Klassen verteilt');
    expect(plaetzeText({ gesamt: 48, verteilt: 60 }, true)).toBe('48 Plätze, aber 60 auf die Klassen verteilt');
    expect(plaetzeText({ gesamt: 48, verteilt: 0 }, false)).toBe('48 Plätze');
  });

  it('trifft Einzahl und Mehrzahl', () => {
    expect(anzahl(1, 'Klasse', 'Klassen')).toBe('1 Klasse');
    expect(anzahl(0, 'Klasse', 'Klassen')).toBe('0 Klassen');
    expect(anzahl(2, 'Klasse', 'Klassen')).toBe('2 Klassen');
  });
});
