import { TestBed } from '@angular/core/testing';
import { Figur } from '../api/planung-api';
import { AuflagenSchema } from './auflagen-schema';

const spalte = (x: number) => [43, 65, 87].map((y) => ({ x, y, durchmesser: 20 }));

/** Links eine 60er für A und C, rechts zwei Dreifachspots für B und D (SpO 6.4.1.2.2 und 6.4.1.2.3). */
const SECHZIG_UND_SPOTS: Figur[] = [
  { auflage: '60-cm-Auflage', kurz: '60-cm-Auflage', haelfte: 'LINKS', buchstaben: 'A C', kreise: [{ x: 32.5, y: 65, durchmesser: 60 }] },
  { auflage: 'Vertikale Dreifachauflage', kurz: 'Spot', haelfte: 'RECHTS', buchstaben: 'B', kreise: spalte(81.25) },
  { auflage: 'Vertikale Dreifachauflage', kurz: 'Spot', haelfte: 'RECHTS', buchstaben: 'D', kreise: spalte(113.75) },
];

describe('Schema der Auflagen (07 K3)', () => {
  it('zeichnet eine 60er und zwei Spots mit den richtigen Buchstaben', () => {
    const f = TestBed.createComponent(AuflagenSchema);
    f.componentRef.setInput('figuren', SECHZIG_UND_SPOTS);
    f.detectChanges();
    const el = f.nativeElement as HTMLElement;
    const figuren = Array.from(el.querySelectorAll('g.figur'));
    expect(figuren.map((g) => g.getAttribute('data-buchstaben'))).toEqual(['A C', 'B', 'D']);
    expect(figuren.map((g) => g.querySelectorAll('circle.ring').length)).toEqual([1, 3, 3]);
    expect(figuren[0].querySelector('circle.ring')?.getAttribute('r')).toBe('30');
    expect(el.querySelector('line.trennlinie')).not.toBeNull();
    expect(el.querySelector('svg')?.getAttribute('aria-label')).toBe('60-cm-Auflage für A C, Spot für B, Spot für D');
  });

  it('zeigt bei einer Auflage für alle keine Trennlinie', () => {
    const f = TestBed.createComponent(AuflagenSchema);
    f.componentRef.setInput('figuren', [
      { auflage: '122-cm-Auflage', kurz: '122-cm-Auflage', haelfte: null, buchstaben: 'A B C D', kreise: [{ x: 65, y: 65, durchmesser: 122 }] },
    ]);
    f.detectChanges();
    expect((f.nativeElement as HTMLElement).querySelector('line.trennlinie')).toBeNull();
  });
});
