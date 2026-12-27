// Die Tests laufen in Node, die Typen dafür sind bewusst nicht eingebunden.
// @ts-expect-error node:fs ohne @types/node
import * as fs from 'node:fs';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { UeberSeite } from './ueber-seite';

declare const process: { cwd(): string };
const { readFileSync } = fs as unknown as { readFileSync(p: string, k: string): string };
const web = process.cwd();

describe('Über Apollon', () => {
  it('zeigt das eigene Logo', () => {
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
    const seite = TestBed.createComponent(UeberSeite);
    seite.detectChanges();
    const bild = seite.nativeElement.querySelector('img') as HTMLImageElement;
    expect(bild.getAttribute('src')).toBe('/apollon-logo.svg');
    expect(readFileSync(web + '/public/apollon-logo.svg', 'utf8')).toContain('<svg');
  });

  it('Browser und Programm tragen dasselbe Logo', () => {
    const lies = (p: string) => readFileSync(web + p, 'base64');
    expect(lies('/public/favicon.ico')).toBe(lies('/../installer/apollon.ico'));
    expect(lies('/public/apollon-logo.svg')).toBe(lies('/../installer/apollon-logo.svg'));
  });
});
