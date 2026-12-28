// Die Tests laufen in Node, die Typen dafür sind bewusst nicht eingebunden.
// @ts-expect-error node:fs ohne @types/node
import * as fs from 'node:fs';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Stil } from '../api/stil-api';
import { ergebnisHtml } from '../wizard/abschluss/ergebnis-html';
import { StilSeite } from './stil-seite';

declare const process: { cwd(): string };
const lies = (p: string) => (fs as unknown as { readFileSync(p: string, k: string): string }).readFileSync(process.cwd() + '/' + p, 'utf8');

const standard: Stil = {
  oberflaeche: { eigen: false, akzent: '#0062cc', grund: '#f2f2f7', schriftart: 'SYSTEM', stufe: 'NORMAL' },
  monitor: { eigen: false, grund: '#0b0f17', karte: '#151b26', text: '#f5f7fa', ueberschrift: '#7cbcff', hervorhebung: '#ffd60a', stufe: 'NORMAL' },
};
const stil: Stil = { oberflaeche: { ...standard.oberflaeche, eigen: true, akzent: '#ffd60a' }, monitor: { ...standard.monitor, grund: '#ffffff' } };

describe('Seite „Stil“ (22 N1)', () => {
  let http: HttpTestingController;
  let f: ComponentFixture<StilSeite>;
  const el = () => f.nativeElement as HTMLElement;
  const knopf = (text: string) => [...el().querySelectorAll('button')].filter((b) => b.textContent?.includes(text));

  /** Der Server meldet Gelb als schlecht lesbar, der Akzent steht als Token in der Antwort. */
  async function pruefungen(): Promise<void> {
    await Promise.resolve();
    http.match('/api/stil/pruefen').forEach((r) => {
      const s = r.request.body as Stil;
      r.flush({ oberflaeche: { probleme: s.oberflaeche.akzent === '#ffd60a' ? ['Links auf weißen Karten: schlecht zu lesen'] : [], token: { '--ds-akzent': s.oberflaeche.akzent } },
        monitor: { probleme: s.monitor.grund === '#ffffff' ? ['Text auf dem Hintergrund: schlecht zu lesen'] : [], token: { '--mo-grund': s.monitor.grund } } });
    });
    await f.whenStable();
    f.detectChanges();
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    f = TestBed.createComponent(StilSeite);
    f.detectChanges();
    http.expectOne('/api/stil').flush({ stil, standard, schriftarten: [{ wert: 'SYSTEM', text: 'Standard' }], stufen: [{ wert: 'NORMAL', text: 'Normal' }] });
    await f.whenStable();
    await pruefungen();
  });

  it('nennt schlecht Lesbares nur, wo der eigene Stil gilt, und sperrt das Speichern', () => {
    expect(el().textContent).toContain('Links auf weißen Karten');
    expect(el().textContent).not.toContain('Text auf dem Hintergrund: schlecht');
    expect(knopf('Speichern')[0].disabled).toBe(true);
  });

  it('die Vorschau zeigt beim Standard den Standard, auch wenn eigene Werte gemerkt sind', () => {
    expect(el().querySelector<HTMLElement>('.vorschau-oberflaeche')!.style.getPropertyValue('--ds-akzent')).toBe('#ffd60a');
    expect(el().querySelector<HTMLElement>('.vorschau-monitor')!.style.getPropertyValue('--mo-grund')).toBe('#0b0f17');
  });

  it('„Auf Standard zurücksetzen“ füllt die Werte und bleibt beim eigenen Stil, danach lässt sich speichern', async () => {
    knopf('Auf Standard zurücksetzen')[0].click();
    await pruefungen();
    expect(knopf('Speichern')[0].disabled).toBe(false);
    knopf('Speichern')[0].click();
    const r = http.expectOne({ method: 'PUT', url: '/api/stil' });
    expect((r.request.body as Stil).oberflaeche).toEqual({ ...standard.oberflaeche, eigen: true });
    expect((r.request.body as Stil).monitor).toEqual(stil.monitor);
    r.flush(r.request.body);
    await f.whenStable();
    f.detectChanges();
    expect(el().textContent).toContain('Der Stil ist gespeichert');
  });

  it('/stil.css kommt nach dem eigenen CSS und nur am Bildschirm, die HTML-Datei der Ergebnisse kennt ihn nicht', () => {
    const index = lies('src/index.html');
    expect(index).toContain('<link rel="stylesheet" href="/stil.css" media="screen"');
    // Angular hängt sein CSS ans Ende von head
    expect(index.indexOf('/stil.css"')).toBeGreaterThan(index.indexOf('<body>'));
    const html = ergebnisHtml({ gesamttitel: 'T', typBezeichnung: 'Halle', datum: '2027-01-23', klassen: [], mannschaften: [] } as unknown as Parameters<typeof ergebnisHtml>[0]);
    expect(html).not.toMatch(/stil\.css|var\(--/);
  });
});
