import { ChangeDetectionStrategy, Component, ElementRef, computed, effect, input, model, viewChild } from '@angular/core';
import { AmpelWert, ringAnteil, ringStrich, segmentZiel } from './design-logik';

export type SegmentWahl<T> = { wert: T; text: string };

/**
 * Segmentsteuerung statt Auswahlknöpfen. Bedienung wie eine Radiogruppe:
 * Tab springt auf die gewählte Option, Pfeiltasten wechseln die Wahl.
 */
@Component({
  selector: 'ds-segment',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="ds-segment" [class.gross]="gross()" role="radiogroup" [attr.aria-label]="beschriftung()">
      @for (o of optionen(); track o.wert; let i = $index) {
        <button type="button" role="radio" [attr.aria-checked]="o.wert === wert()" [tabindex]="o.wert === wert() ? 0 : -1"
                (click)="wert.set(o.wert)" (keydown)="taste($event, i)">{{ o.text }}</button>
      }
    </div>
  `,
})
export class DsSegment<T> {
  readonly optionen = input.required<SegmentWahl<T>[]>();
  readonly beschriftung = input.required<string>();
  readonly gross = input(false);
  readonly wert = model.required<T>();

  protected taste(e: KeyboardEvent, i: number): void {
    const ziel = segmentZiel(i, e.key, this.optionen().length);
    if (ziel == null) return;
    e.preventDefault();
    this.wert.set(this.optionen()[ziel].wert);
    const knoepfe = (e.currentTarget as HTMLElement).parentElement?.querySelectorAll('button');
    knoepfe?.[ziel]?.focus();
  }
}

/** Schalter für Ja oder Nein. Ein echter Knopf mit role="switch", Leertaste und Eingabe schalten. */
@Component({
  selector: 'ds-schalter',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <button type="button" class="ds-schalter" role="switch" [attr.aria-checked]="an()" [attr.aria-label]="beschriftung()"
            (click)="an.set(!an())"></button>
  `,
})
export class DsSchalter {
  readonly an = model.required<boolean>();
  readonly beschriftung = input.required<string>();
}

/** Fortschrittsring statt Ampelpunkt. Voll und grün mit Haken heißt erledigt. */
@Component({
  selector: 'ds-ring',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <span class="ds-ring" [class.fertig]="anteil() >= 1" role="img" [attr.aria-label]="text()">
      <svg [attr.width]="groesse()" [attr.height]="groesse()" viewBox="0 0 36 36" aria-hidden="true">
        <circle class="spur" cx="18" cy="18" r="15" fill="none" stroke-width="3.5" />
        <circle class="bogen" cx="18" cy="18" r="15" fill="none" stroke-width="3.5" stroke-linecap="round"
                [attr.stroke-dasharray]="strich()" />
      </svg>
      @if (anteil() >= 1) { <span class="ds-icon i-haken" aria-hidden="true"></span> }
    </span>
  `,
})
export class DsRing {
  readonly ampel = input.required<AmpelWert>();
  readonly erledigt = input<number | null>(null);
  readonly gesamt = input<number | null>(null);
  readonly groesse = input(28);
  /** Vorlesetext, z. B. "begonnen" */
  readonly text = input('');

  protected readonly anteil = computed(() => ringAnteil(this.ampel(), this.erledigt(), this.gesamt()));
  protected readonly strich = computed(() => ringStrich(this.anteil(), 15));
}

/**
 * Blatt: Dialog, der am Laptop in der Mitte erscheint und auf dem Tablet von unten hereinfährt.
 * Baut auf dem dialog-Element auf, damit Fokus, Escape und Vorlesen wie gewohnt funktionieren.
 */
@Component({
  selector: 'ds-blatt',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <dialog #dialog class="ds-blatt" [attr.aria-label]="titel()" (close)="offen.set(false)">
      <div class="ds-blatt-griff" aria-hidden="true"></div>
      <div class="ds-blatt-kopf">
        <h2 class="ds-titel-2 ds-raum">{{ titel() }}</h2>
        <button type="button" class="ds-knopf schlicht" (click)="offen.set(false)">Schließen</button>
      </div>
      <div class="ds-blatt-inhalt"><ng-content /></div>
    </dialog>
  `,
})
export class DsBlatt {
  readonly titel = input.required<string>();
  readonly offen = model(false);

  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  constructor() {
    effect(() => {
      const d = this.dialog().nativeElement;
      if (this.offen() && !d.open) d.showModal?.();
      if (!this.offen() && d.open) d.close();
    });
  }
}
