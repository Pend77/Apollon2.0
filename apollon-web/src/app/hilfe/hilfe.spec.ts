// Die Tests laufen in Node, die Typen dafür sind bewusst nicht eingebunden.
// @ts-expect-error node:fs ohne @types/node
import * as fs from 'node:fs';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { anker, teilBis } from '../shared/markdown';
import { SCHRITT_KURZ } from '../wizard/turnier-anlegen/turnier-anlegen';
import { zugriffVergessen } from '../zugriff/zugriff';
import { HilfeSeiteAnzeige } from './hilfe-seite';
import { HILFE_SEITEN } from './hilfe-seiten';

declare const process: { cwd(): string };
const { readFileSync, existsSync, readdirSync } = fs as unknown as {
  readFileSync(p: string, k: string): string; existsSync(p: string): boolean; readdirSync(p: string, o: { recursive: true }): string[];
};
const web = process.cwd();
const ORDNER = web + '/public/anleitung/';

function lies(id: string): string {
  const s = HILFE_SEITEN.find((x) => x.id === id);
  if (!s) throw new Error('Keine Hilfeseite ' + id);
  return teilBis(readFileSync(s.datei ? web + '/../docs/' + s.datei : ORDNER + id + '.md', 'utf8'), '# Teil 2').replace(/\r/g, '');
}

function quellen(wurzel: string, endung: RegExp): { datei: string; text: string }[] {
  return readdirSync(wurzel, { recursive: true }).map((d) => d.replace(/\\/g, '/'))
    .filter((d) => endung.test(d) && !d.endsWith('.spec.ts') && !d.startsWith('hilfe/'))
    .map((d) => ({ datei: d, text: readFileSync(wurzel + '/' + d, 'utf8') }));
}
const oberflaeche = quellen(web + '/src/app', /\.(ts|html)$/);
const glatt = (t: string) => t.replace(/<[^>]*>/g, ' ').replace(/&amp;/g, '&').replace(/\s+/g, ' ');
const alles = glatt(oberflaeche.map((q) => q.text).join('\n'));
const ziele = (id: string) => [...lies(id).matchAll(/^#{1,3} (.*)$/gm)].map((m) => anker(m[1]));

function pruefeStelle(stelle: string, wo: string): void {
  const [id, sprung] = stelle.split('#');
  expect(HILFE_SEITEN.map((s) => s.id), wo).toContain(id);
  if (sprung) expect(ziele(id), wo + ' ' + stelle).toContain(sprung);
}

describe('Hilfe (07 J1)', () => {
  it('jede Seite im Inhaltsverzeichnis hat einen Text mit Überschrift', () => {
    for (const s of HILFE_SEITEN) expect(lies(s.id), s.id).toMatch(/^# /);
  });

  it('jeder „?“-Knopf führt zu einer Stelle, die es gibt', () => {
    let n = 0;
    for (const q of oberflaeche) for (const m of q.text.matchAll(/<app-hilfe stelle="([^"]+)"/g)) {
      pruefeStelle(m[1], q.datei);
      n++;
    }
    expect(n).toBeGreaterThan(25);
    for (const s of Object.values(SCHRITT_KURZ)) pruefeStelle('turnier#' + anker(s), 'W1');
    const w3 = oberflaeche.find((q) => q.datei.endsWith('scheibenplan-wizard.ts'))!.text;
    const fragen = [.../fragen[^=]*=\s*[[{]([\s\S]*?)[\]}];/.exec(w3)![1].matchAll(/'([^']+)'/g)].map((m) => m[1]);
    expect(fragen.length).toBeGreaterThan(2);
    for (const t of fragen) pruefeStelle('scheibenplan#' + anker(t), 'W3');
    for (const t of ['neu-eingeben', 'aus-frueheren-turnieren', 'datei-importieren']) pruefeStelle('teilnehmer#' + t, 'W2');
  });

  it('Links und Bilder in den Texten gibt es, nichts zeigt ins Internet', () => {
    for (const s of HILFE_SEITEN) {
      const md = lies(s.id);
      if (!s.datei) expect(md, s.id).not.toMatch(/https?:/);
      for (const m of md.matchAll(/!\[[^\]]*\]\(([^)]+)\)/g)) expect(existsSync(web + '/public' + m[1]), s.id + ' ' + m[1]).toBe(true);
      for (const m of md.matchAll(/(?<!!)\[[^\]]+\]\(\/hilfe\/([^)]+)\)/g)) {
        pruefeStelle(m[1], s.id);
        // Tablets sehen nur die Seiten für Helfer
        if (s.helfer) expect(HILFE_SEITEN.find((x) => x.id === m[1].split('#')[0])?.helfer, s.id).toBe(true);
      }
    }
  });

  it('fett gesetzte Knöpfe heißen in der Oberfläche genauso', () => {
    const begriffe = ['Scheiben', 'Startgruppe', 'Durchgang'];
    const fehlt: string[] = [];
    // Die Anleitung zur KI nennt vor allem Knöpfe auf den Seiten der Anbieter, sie bleibt deshalb außen vor
    for (const s of HILFE_SEITEN.filter((x) => !x.datei)) for (const m of lies(s.id).matchAll(/\*\*([^*]+)\*\*/g)) {
      const t = m[1].replace(/\s+/g, ' ');
      if (/[.:]$/.test(t) || begriffe.includes(t) || alles.includes(t)) continue;
      fehlt.push(s.id + ': ' + t);
    }
    expect(fehlt).toEqual([]);
  });

  it('in Anführungszeichen genannte Meldungen und Namen stehen so im Programm', () => {
    const server = glatt(quellen(web + '/../apollon-server/src/main/java', /\.java$/).concat(quellen(web + '/../apollon-domain/src/main/java', /\.java$/)).map((q) => q.text).join('\n'));
    const fehlt: string[] = [];
    for (const s of HILFE_SEITEN.filter((x) => !x.datei)) for (const m of lies(s.id).matchAll(/„([^“]+)“/g)) {
      const t = m[1].replace(/\*\*/g, '').replace(/[.,]$/, '');
      if (!alles.includes(t) && !server.includes(t)) fehlt.push(s.id + ': ' + t);
    }
    expect(fehlt).toEqual([]);
  });

  it('schreibt ohne Gedankenstriche und Semikolons', () => {
    for (const s of HILFE_SEITEN.filter((x) => !x.datei)) expect(lies(s.id), s.id).not.toMatch(/[–—;]/);
  });

  async function anzeige(laptop: boolean, thema?: string): Promise<HTMLElement> {
    zugriffVergessen();
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
    const f = TestBed.createComponent(HilfeSeiteAnzeige);
    if (thema) f.componentRef.setInput('thema', thema);
    f.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.match('/api/system/zugriff').forEach((r) => r.flush({ laptop }));
    f.detectChanges();
    http.match((r) => r.url.startsWith('/anleitung/')).filter((r) => !r.cancelled).forEach((r) => r.flush('# Titel\n\nText'));
    await f.whenStable();
    f.detectChanges();
    return f.nativeElement as HTMLElement;
  }

  it('Tablets sehen nur die Seiten für Helfer', async () => {
    const el = await anzeige(false);
    expect([...el.querySelectorAll('.ds-liste a')].map((a) => a.getAttribute('href'))).toEqual(['/hilfe/tablets']);
    expect(el.querySelector('a.ds-zurueck')?.getAttribute('href')).toBe('/eingabe');
  });

  it('eine Seite der Turnierleitung öffnet am Tablet nicht', async () => {
    const el = await anzeige(false, 'turnier');
    expect(el.textContent).toContain('nur am Laptop');
    expect(el.querySelector('article')).toBeNull();
  });

  it('am Laptop steht das ganze Verzeichnis', async () => {
    const el = await anzeige(true);
    expect(el.querySelectorAll('.ds-liste a').length).toBe(HILFE_SEITEN.length);
  });
});
