import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { DsSchalter, DsSegment, SegmentWahl } from './bausteine';
import { ringAnteil, ringStrich, segmentZiel } from './design-logik';

describe('Designsystem (07 A3)', () => {
  describe('Fortschrittsring', () => {
    it('ist leer, halb oder voll nach der Ampel', () => {
      expect(ringAnteil('GRAU')).toBe(0);
      expect(ringAnteil('GELB')).toBe(0.5);
      expect(ringAnteil('GRUEN')).toBe(1);
    });

    it('folgt bei gelb den Zahlen, sieht aber nie leer oder fertig aus', () => {
      expect(ringAnteil('GELB', 24, 48)).toBe(0.5);
      expect(ringAnteil('GELB', 0, 48)).toBe(0.05);
      expect(ringAnteil('GELB', 48, 48)).toBe(0.95);
      expect(ringAnteil('GELB', 3, 0)).toBe(0.5);
    });

    it('zeichnet den Bogen passend zum Umfang', () => {
      const umfang = 2 * Math.PI * 15;
      expect(ringStrich(0, 15)).toBe(`0.00 ${umfang.toFixed(2)}`);
      expect(ringStrich(1, 15)).toBe(`${umfang.toFixed(2)} ${umfang.toFixed(2)}`);
      expect(ringStrich(2, 15)).toBe(ringStrich(1, 15));
    });
  });

  describe('Tastatur in der Segmentsteuerung', () => {
    it('wechselt mit den Pfeilen und beginnt am Ende vorne', () => {
      expect(segmentZiel(0, 'ArrowRight', 3)).toBe(1);
      expect(segmentZiel(2, 'ArrowRight', 3)).toBe(0);
      expect(segmentZiel(0, 'ArrowLeft', 3)).toBe(2);
      expect(segmentZiel(1, 'ArrowUp', 3)).toBe(0);
      expect(segmentZiel(1, 'Home', 3)).toBe(0);
      expect(segmentZiel(0, 'End', 3)).toBe(2);
    });

    it('lässt andere Tasten durch', () => {
      expect(segmentZiel(0, 'Tab', 3)).toBeNull();
      expect(segmentZiel(0, 'Enter', 3)).toBeNull();
      expect(segmentZiel(0, 'ArrowRight', 0)).toBeNull();
    });
  });

  describe('Bausteine im Browser', () => {
    @Component({
      imports: [DsSegment, DsSchalter],
      template: `
        <ds-segment [optionen]="optionen" [(wert)]="wahl" beschriftung="Wo wird geschossen?" />
        <ds-schalter [(an)]="an" beschriftung="Gibt es ein Finale?" />
      `,
    })
    class Gastgeber {
      optionen: SegmentWahl<string>[] = [
        { wert: 'halle', text: 'Halle' },
        { wert: 'freien', text: 'Freien' },
      ];
      wahl = signal('halle');
      an = signal(false);
    }

    it('Segment: nur die gewählte Option ist per Tab erreichbar, Pfeil rechts wählt die nächste', async () => {
      const f = TestBed.createComponent(Gastgeber);
      await f.whenStable();
      const knoepfe = f.nativeElement.querySelectorAll('[role="radio"]') as NodeListOf<HTMLButtonElement>;
      expect(knoepfe[0].getAttribute('aria-checked')).toBe('true');
      expect(knoepfe[0].tabIndex).toBe(0);
      expect(knoepfe[1].tabIndex).toBe(-1);

      knoepfe[0].dispatchEvent(new KeyboardEvent('keydown', { key: 'ArrowRight', bubbles: true }));
      await f.whenStable();
      expect(f.componentInstance.wahl()).toBe('freien');
      expect(knoepfe[1].getAttribute('aria-checked')).toBe('true');
      expect(document.activeElement === knoepfe[1] || !document.body.contains(knoepfe[1])).toBe(true);
    });

    it('Schalter: ist ein Knopf mit role switch und schaltet beim Klick', async () => {
      const f = TestBed.createComponent(Gastgeber);
      await f.whenStable();
      const schalter = f.nativeElement.querySelector('[role="switch"]') as HTMLButtonElement;
      expect(schalter.tagName).toBe('BUTTON');
      expect(schalter.getAttribute('aria-label')).toBe('Gibt es ein Finale?');
      expect(schalter.getAttribute('aria-checked')).toBe('false');
      schalter.click();
      await f.whenStable();
      expect(f.componentInstance.an()).toBe(true);
      expect(schalter.getAttribute('aria-checked')).toBe('true');
    });
  });
});
