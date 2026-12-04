import { Routes } from '@angular/router';
import { Ablaufleiste } from './ablauf/ablaufleiste';
import { TurnierListe } from './ablauf/turnier-liste';
import { EingabeScheibe } from './eingabe/eingabe-scheibe';
import { EingabeScheiben } from './eingabe/eingabe-scheiben';
import { EingabeStart } from './eingabe/eingabe-start';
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

/** Neue Hauptpfade müssen auch in SpaWeiterleitung.java eingetragen werden. */
export const routes: Routes = [
  { path: '', component: TurnierListe, title: 'Apollon Neu' },
  { path: 'turnier/neu', component: TurnierAnlegen, title: 'Turnier anlegen' },
  { path: 'turnier/:id', component: Ablaufleiste, title: 'Turnier' },
  { path: 'turnier/:id/teilnehmer', component: TeilnehmerSeite, title: 'Teilnehmer' },
  { path: 'turnier/:id/scheibenplan', component: ScheibenplanWizard, title: 'Scheibenplan' },
  { path: 'turnier/:id/turniertag', component: TurniertagSeite, title: 'Turniertag' },
  { path: 'turnier/:id/zettel', component: ZettelSeite, title: 'Zettel erfassen' },
  { path: 'turnier/:id/gleichstaende', component: GleichstaendeSeite, title: 'Gleichstände' },
  { path: 'turnier/:id/finale', component: FinaleSeite, title: 'Finale' },
  { path: 'turnier/:id/drucken', component: DruckenSeite, title: 'Drucken' },
  { path: 'turnier/:id/abschluss', component: AbschlussSeite, title: 'Abschluss' },
  { path: 'turnier/:id/aenderungen', component: AenderungenSeite, title: 'Änderungen' },
  { path: 'druck/:id/:dokument', component: Druckansicht, title: 'Druck' },
  { path: 'eingabe', component: EingabeStart, title: 'Ergebnisse eingeben' },
  { path: 'eingabe/:id', component: EingabeScheiben, title: 'Ergebnisse eingeben' },
  { path: 'eingabe/:id/:durchgang/:scheibe', component: EingabeScheibe, title: 'Ergebnisse eingeben' },
  { path: 'monitor/:id', component: Monitor, title: 'Monitor' },
  /** Entwurf des Designsystems zur Freigabe (07 A3) */
  { path: 'entwurf', loadComponent: () => import('./entwurf/entwurf-seite').then((m) => m.EntwurfSeite), title: 'Entwurf Design' },
  { path: '**', redirectTo: '' },
];
