import { Routes } from '@angular/router';
import { TurnierListe } from './ablauf/turnier-liste';
import { nurLaptop } from './zugriff/zugriff';

/** Neue Hauptpfade müssen auch in SpaWeiterleitung.java eingetragen werden. */
export const routes: Routes = [
  { path: '', component: TurnierListe, canActivate: [nurLaptop], title: 'Apollon Neu' },
  { path: 'turnier/neu', loadComponent: () => import('./wizard/turnier-anlegen/turnier-anlegen').then((m) => m.TurnierAnlegen), canActivate: [nurLaptop], title: 'Turnier anlegen' },
  /** Alle Seiten eines Turniers im selben Rahmen mit den acht Stationen (14 M17) */
  {
    path: 'turnier/:id',
    loadComponent: () => import('./ablauf/turnier-rahmen').then((m) => m.TurnierRahmen),
    canActivate: [nurLaptop],
    children: [
      { path: '', loadComponent: () => import('./ablauf/ablaufleiste').then((m) => m.Ablaufleiste), title: 'Turnier' },
      /** W1 im Änderungsmodus (14 M3) */
      { path: 'einstellungen', loadComponent: () => import('./wizard/turnier-anlegen/turnier-anlegen').then((m) => m.TurnierAnlegen), title: 'Einstellungen ändern' },
      { path: 'teilnehmer', loadComponent: () => import('./wizard/teilnehmer/teilnehmer-seite').then((m) => m.TeilnehmerSeite), title: 'Teilnehmer' },
      { path: 'scheibenplan', loadComponent: () => import('./wizard/scheibenplan/scheibenplan-wizard').then((m) => m.ScheibenplanWizard), title: 'Scheibenplan' },
      { path: 'turniertag', loadComponent: () => import('./wizard/turniertag/turniertag-seite').then((m) => m.TurniertagSeite), title: 'Turniertag' },
      { path: 'zettel', loadComponent: () => import('./wizard/turniertag/zettel-seite').then((m) => m.ZettelSeite), title: 'Zettel erfassen' },
      { path: 'gleichstaende', loadComponent: () => import('./wizard/gleichstaende/gleichstaende-seite').then((m) => m.GleichstaendeSeite), title: 'Gleichstände' },
      { path: 'finale', loadComponent: () => import('./wizard/finale/finale-seite').then((m) => m.FinaleSeite), title: 'Finale' },
      { path: 'drucken', loadComponent: () => import('./wizard/drucken/drucken-seite').then((m) => m.DruckenSeite), title: 'Drucken' },
      /** Ausschreibung ausfüllen und herunterladen (11 L3) */
      { path: 'ausschreibung', loadComponent: () => import('./wizard/ausschreibung/ausschreibung-seite').then((m) => m.AusschreibungSeite), title: 'Ausschreibung' },
      /** Export mit eigenen Spalten (14 M12) */
      { path: 'export', loadComponent: () => import('./wizard/export/export-seite').then((m) => m.ExportSeite), title: 'Export' },
      { path: 'abschluss', loadComponent: () => import('./wizard/abschluss/abschluss-seite').then((m) => m.AbschlussSeite), title: 'Abschluss' },
      { path: 'aenderungen', loadComponent: () => import('./wizard/abschluss/aenderungen-seite').then((m) => m.AenderungenSeite), title: 'Änderungen' },
    ],
  },
  { path: 'druck/:id/:dokument', loadComponent: () => import('./druck/druckansicht').then((m) => m.Druckansicht), canActivate: [nurLaptop], title: 'Druck' },
  /** Stammdaten: Rekorde (07 F1) */
  { path: 'rekorde', loadComponent: () => import('./stamm/rekorde-seite').then((m) => m.RekordeSeite), canActivate: [nurLaptop], title: 'Rekorde' },
  /** Stammdaten: Schützen und Vereine pflegen (14 M4) */
  { path: 'schuetzen', loadComponent: () => import('./stamm/schuetzen-seite').then((m) => m.SchuetzenSeite), canActivate: [nurLaptop], title: 'Schützen' },
  { path: 'vereine', loadComponent: () => import('./stamm/vereine-seite').then((m) => m.VereineSeite), canActivate: [nurLaptop], title: 'Vereine' },
  /** Stammdaten: Logos und Wappen (14 M13) */
  { path: 'urkunden', loadComponent: () => import('./stamm/urkunden-seite').then((m) => m.UrkundenSeite), canActivate: [nurLaptop], title: 'Urkunden' },
  { path: 'logos', loadComponent: () => import('./stamm/logos-seite').then((m) => m.LogosSeite), canActivate: [nurLaptop], title: 'Logos und Wappen' },
  /** Stammdaten: eigener Stil für Oberfläche und Monitor (22 N1) */
  { path: 'stil', loadComponent: () => import('./stamm/stil-seite').then((m) => m.StilSeite), canActivate: [nurLaptop], title: 'Stil' },
  { path: 'vorlagen', loadComponent: () => import('./stamm/vorlagen-seite').then((m) => m.VorlagenSeite), canActivate: [nurLaptop], title: 'Vorlagen' },
  /** Einstellungen am Laptop, bisher nur die KI (07 I1) */
  /** Hilfe im Programm (07 J1), der Teil für Helfer auch auf dem Tablet */
  { path: 'hilfe', loadComponent: () => import('./hilfe/hilfe-seite').then((m) => m.HilfeSeiteAnzeige), title: 'Hilfe' },
  { path: 'hilfe/:thema', loadComponent: () => import('./hilfe/hilfe-seite').then((m) => m.HilfeSeiteAnzeige), title: 'Hilfe' },
  { path: 'anleitung/ki', redirectTo: 'hilfe/ki' },
  { path: 'ueber', loadComponent: () => import('./hilfe/ueber-seite').then((m) => m.UeberSeite), canActivate: [nurLaptop], title: 'Über Apollon' },
  { path: 'einstellungen', loadComponent: () => import('./stamm/einstellungen-seite').then((m) => m.EinstellungenSeite), canActivate: [nurLaptop], title: 'Einstellungen' },
  /** Sicherung herunterladen und zurückspielen (14 M1), auch ohne Turnier */
  { path: 'sicherung', loadComponent: () => import('./stamm/sicherung-seite').then((m) => m.SicherungSeite), canActivate: [nurLaptop], title: 'Sicherung' },
  /** Daten des alten Apollon einlesen (14 M15) */
  { path: 'altes-apollon', loadComponent: () => import('./stamm/altdaten-seite').then((m) => m.AltdatenSeite), canActivate: [nurLaptop], title: 'Altes Apollon einlesen' },
  { path: 'eingabe', loadComponent: () => import('./eingabe/eingabe-start').then((m) => m.EingabeStart), title: 'Ergebnisse eingeben' },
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
  { path: 'eingabe/:id', loadComponent: () => import('./eingabe/eingabe-scheiben').then((m) => m.EingabeScheiben), title: 'Ergebnisse eingeben' },
  /** Finalmatch auf dem Tablet (07 D3). Vor der Scheibe, sonst hielte der Router „finale“ für eine Startgruppe. */
  { path: 'eingabe/:id/finale/:match', loadComponent: () => import('./eingabe/finale/eingabe-match').then((m) => m.EingabeMatch), title: 'Finale eingeben' },
  { path: 'eingabe/:id/:durchgang/:scheibe', loadComponent: () => import('./eingabe/eingabe-scheibe').then((m) => m.EingabeScheibe), title: 'Ergebnisse eingeben' },
  { path: 'monitor/:id', loadComponent: () => import('./monitor/monitor').then((m) => m.Monitor), title: 'Monitor' },
  /** Öffentlicher Finalbaum (07 D4), aus dem WLAN erreichbar */
  { path: 'finale/:id', loadComponent: () => import('./finale/finalbaum-seite').then((m) => m.FinalbaumSeite), title: 'Finale' },
  /** Hinweis für Tablets, die eine Seite der Turnierleitung aufrufen */
  { path: 'nur-laptop', loadComponent: () => import('./zugriff/nur-laptop').then((m) => m.NurLaptop), title: 'Nur am Laptop' },
  { path: '**', redirectTo: '' },
];
