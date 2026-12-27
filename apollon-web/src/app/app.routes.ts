import { Routes } from '@angular/router';
import { Ablaufleiste } from './ablauf/ablaufleiste';
import { TurnierListe } from './ablauf/turnier-liste';
import { EingabeScheibe } from './eingabe/eingabe-scheibe';
import { EingabeScheiben } from './eingabe/eingabe-scheiben';
import { EingabeStart } from './eingabe/eingabe-start';
import { EingabeMatch } from './eingabe/finale/eingabe-match';
import { FinalbaumSeite } from './finale/finalbaum-seite';
import { Monitor } from './monitor/monitor';
import { ScheibenplanWizard } from './wizard/scheibenplan/scheibenplan-wizard';
import { TeilnehmerSeite } from './wizard/teilnehmer/teilnehmer-seite';
import { TurnierAnlegen } from './wizard/turnier-anlegen/turnier-anlegen';
import { AbschlussSeite } from './wizard/abschluss/abschluss-seite';
import { AenderungenSeite } from './wizard/abschluss/aenderungen-seite';
import { Druckansicht } from './druck/druckansicht';
import { DruckenSeite } from './wizard/drucken/drucken-seite';
import { FinaleSeite } from './wizard/finale/finale-seite';
import { GleichstaendeSeite } from './wizard/gleichstaende/gleichstaende-seite';
import { TurniertagSeite } from './wizard/turniertag/turniertag-seite';
import { ZettelSeite } from './wizard/turniertag/zettel-seite';
import { NurLaptop } from './zugriff/nur-laptop';
import { nurLaptop } from './zugriff/zugriff';

/** Neue Hauptpfade müssen auch in SpaWeiterleitung.java eingetragen werden. */
export const routes: Routes = [
  { path: '', component: TurnierListe, canActivate: [nurLaptop], title: 'Apollon Neu' },
  { path: 'turnier/neu', component: TurnierAnlegen, canActivate: [nurLaptop], title: 'Turnier anlegen' },
  { path: 'turnier/:id', component: Ablaufleiste, canActivate: [nurLaptop], title: 'Turnier' },
  /** W1 im Änderungsmodus (14 M3) */
  { path: 'turnier/:id/einstellungen', component: TurnierAnlegen, canActivate: [nurLaptop], title: 'Einstellungen ändern' },
  { path: 'turnier/:id/teilnehmer', component: TeilnehmerSeite, canActivate: [nurLaptop], title: 'Teilnehmer' },
  { path: 'turnier/:id/scheibenplan', component: ScheibenplanWizard, canActivate: [nurLaptop], title: 'Scheibenplan' },
  { path: 'turnier/:id/turniertag', component: TurniertagSeite, canActivate: [nurLaptop], title: 'Turniertag' },
  { path: 'turnier/:id/zettel', component: ZettelSeite, canActivate: [nurLaptop], title: 'Zettel erfassen' },
  { path: 'turnier/:id/gleichstaende', component: GleichstaendeSeite, canActivate: [nurLaptop], title: 'Gleichstände' },
  { path: 'turnier/:id/finale', component: FinaleSeite, canActivate: [nurLaptop], title: 'Finale' },
  { path: 'turnier/:id/drucken', component: DruckenSeite, canActivate: [nurLaptop], title: 'Drucken' },
  /** Ausschreibung ausfüllen und herunterladen (11 L3) */
  { path: 'turnier/:id/ausschreibung', loadComponent: () => import('./wizard/ausschreibung/ausschreibung-seite').then((m) => m.AusschreibungSeite), canActivate: [nurLaptop], title: 'Ausschreibung' },
  /** Export mit eigenen Spalten (14 M12) */
  { path: 'turnier/:id/export', loadComponent: () => import('./wizard/export/export-seite').then((m) => m.ExportSeite), canActivate: [nurLaptop], title: 'Export' },
  { path: 'turnier/:id/abschluss', component: AbschlussSeite, canActivate: [nurLaptop], title: 'Abschluss' },
  { path: 'turnier/:id/aenderungen', component: AenderungenSeite, canActivate: [nurLaptop], title: 'Änderungen' },
  { path: 'druck/:id/:dokument', component: Druckansicht, canActivate: [nurLaptop], title: 'Druck' },
  /** Stammdaten: Rekorde (07 F1) */
  { path: 'rekorde', loadComponent: () => import('./stamm/rekorde-seite').then((m) => m.RekordeSeite), canActivate: [nurLaptop], title: 'Rekorde' },
  /** Stammdaten: Schützen und Vereine pflegen (14 M4) */
  { path: 'schuetzen', loadComponent: () => import('./stamm/schuetzen-seite').then((m) => m.SchuetzenSeite), canActivate: [nurLaptop], title: 'Schützen' },
  { path: 'vereine', loadComponent: () => import('./stamm/vereine-seite').then((m) => m.VereineSeite), canActivate: [nurLaptop], title: 'Vereine' },
  /** Stammdaten: Logos und Wappen (14 M13) */
  { path: 'urkunden', loadComponent: () => import('./stamm/urkunden-seite').then((m) => m.UrkundenSeite), canActivate: [nurLaptop], title: 'Urkunden' },
  { path: 'logos', loadComponent: () => import('./stamm/logos-seite').then((m) => m.LogosSeite), canActivate: [nurLaptop], title: 'Logos und Wappen' },
  { path: 'vorlagen', loadComponent: () => import('./stamm/vorlagen-seite').then((m) => m.VorlagenSeite), canActivate: [nurLaptop], title: 'Vorlagen' },
  /** Einstellungen am Laptop, bisher nur die KI (07 I1) */
  { path: 'anleitung/ki', loadComponent: () => import('./stamm/anleitung-seite').then((m) => m.AnleitungSeite), title: 'Anleitung zur KI' },
  { path: 'einstellungen', loadComponent: () => import('./stamm/einstellungen-seite').then((m) => m.EinstellungenSeite), canActivate: [nurLaptop], title: 'Einstellungen' },
  /** Sicherung herunterladen und zurückspielen (14 M1), auch ohne Turnier */
  { path: 'sicherung', loadComponent: () => import('./stamm/sicherung-seite').then((m) => m.SicherungSeite), canActivate: [nurLaptop], title: 'Sicherung' },
  /** Daten des alten Apollon einlesen (14 M15) */
  { path: 'altes-apollon', loadComponent: () => import('./stamm/altdaten-seite').then((m) => m.AltdatenSeite), canActivate: [nurLaptop], title: 'Altes Apollon einlesen' },
  { path: 'eingabe', component: EingabeStart, title: 'Ergebnisse eingeben' },
  /** Liga (14 M21), vor den Turnieren, sonst hielte der Router „liga“ für eine Turniernummer */
  { path: 'eingabe/liga/:id', loadComponent: () => import('./liga/liga-tablet').then((m) => m.LigaTablet), title: 'Liga eingeben' },
  { path: 'eingabe/liga/:id/:match', loadComponent: () => import('./liga/liga-tablet').then((m) => m.LigaTabletMatch), title: 'Liga eingeben' },
  { path: 'monitor/liga/:id', loadComponent: () => import('./liga/liga-monitor').then((m) => m.LigaMonitor), title: 'Liga' },
  { path: 'liga', loadComponent: () => import('./liga/liga-liste').then((m) => m.LigaListe), canActivate: [nurLaptop], title: 'Liga' },
  { path: 'liga/neu', loadComponent: () => import('./liga/liga-anlegen').then((m) => m.LigaAnlegen), canActivate: [nurLaptop], title: 'Liga anlegen' },
  { path: 'liga/:id', loadComponent: () => import('./liga/liga-seite').then((m) => m.LigaSeite), canActivate: [nurLaptop], title: 'Liga' },
  { path: 'liga/:id/einstellungen', loadComponent: () => import('./liga/liga-anlegen').then((m) => m.LigaAnlegen), canActivate: [nurLaptop], title: 'Liga ändern' },
  { path: 'liga/:id/mannschaft/:mannschaft', loadComponent: () => import('./liga/liga-mannschaft').then((m) => m.LigaMannschaftSeite), canActivate: [nurLaptop], title: 'Meldeliste' },
  { path: 'liga/:id/tag/:tag', loadComponent: () => import('./liga/liga-tag').then((m) => m.LigaTagSeite), canActivate: [nurLaptop], title: 'Wettkampftag' },
  { path: 'liga/:id/match/:match', loadComponent: () => import('./liga/liga-match').then((m) => m.LigaMatchSeite), canActivate: [nurLaptop], title: 'Match erfassen' },
  { path: 'eingabe/:id', component: EingabeScheiben, title: 'Ergebnisse eingeben' },
  /** Finalmatch auf dem Tablet (07 D3). Vor der Scheibe, sonst hielte der Router „finale“ für eine Startgruppe. */
  { path: 'eingabe/:id/finale/:match', component: EingabeMatch, title: 'Finale eingeben' },
  { path: 'eingabe/:id/:durchgang/:scheibe', component: EingabeScheibe, title: 'Ergebnisse eingeben' },
  { path: 'monitor/:id', component: Monitor, title: 'Monitor' },
  /** Öffentlicher Finalbaum (07 D4), aus dem WLAN erreichbar */
  { path: 'finale/:id', component: FinalbaumSeite, title: 'Finale' },
  /** Hinweis für Tablets, die eine Seite der Turnierleitung aufrufen */
  { path: 'nur-laptop', component: NurLaptop, title: 'Nur am Laptop' },
  /** Entwurf des Designsystems zur Freigabe (07 A3) */
  { path: 'entwurf', loadComponent: () => import('./entwurf/entwurf-seite').then((m) => m.EntwurfSeite), title: 'Entwurf Design' },
  { path: '**', redirectTo: '' },
];
