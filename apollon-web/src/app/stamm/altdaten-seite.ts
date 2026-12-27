import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AltAngaben, AltRekordAngabe, AltRekordZeile, AltTurnierAngabe, AltUebernahme, AltVorschau, AltdatenApi } from '../api/altdaten-api';
import { RekordApi, RekordEbene } from '../api/rekord-api';
import { fehlertext } from '../api/turnier-api';
import { Info } from '../wizard/shared/info';
import { RUNDEN, angabenAus, anzahl, auswahlNach, bericht, berichtText, ergebnisText, rekordStand } from './altdaten-logik';
import { HilfeKnopf } from '../hilfe/hilfe-knopf';

/**
 * Altes Apollon einlesen (14 M15): Dateien wählen, Probelauf ansehen und ergänzen, dann übernehmen. Jede Angabe rechnet der
 * Server neu, hier steht keine Fachregel.
 */
@Component({
  selector: 'app-altdaten-seite',
  imports: [HilfeKnopf, RouterLink, Info],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './altdaten-seite.html',
  styles: '.alt-runde { min-width: 7.5rem; }',
})
export class AltdatenSeite {
  private readonly api = inject(AltdatenApi);
  private readonly rekordApi = inject(RekordApi);

  protected readonly fehler = signal<string | null>(null);
  protected readonly liest = signal(false);
  protected readonly rechnet = signal(false);
  protected readonly speichert = signal(false);
  protected readonly bestaetigt = signal(false);
  protected readonly vorschau = signal<AltVorschau | null>(null);
  protected readonly angaben = signal<AltAngaben | null>(null);
  protected readonly fertig = signal<AltUebernahme | null>(null);
  protected readonly ebenen = signal<RekordEbene[]>([]);

  protected readonly berichte = computed(() => bericht(this.vorschau()?.meldungen ?? []));
  /** Auch schon ergänzte Namen bleiben stehen, damit sie sich noch ändern lassen. */
  protected readonly namenListe = computed(() => [...new Set([...Object.keys(this.angaben()?.namen ?? {}), ...(this.vorschau()?.ohneKomma ?? [])])].sort());
  protected readonly gewaehlt = computed(() => (this.vorschau()?.rekorde?.zeilen ?? []).filter((z) => z.gewaehlt).length);
  protected readonly offeneFragen = computed(() => (this.vorschau()?.rekorde?.zeilen ?? []).filter((z) => z.frage && !z.fehler && !z.vorhanden && !z.gewaehlt));
  protected readonly mitGebiet = computed(() => this.ebenen().find((e) => e.schluessel === this.angaben()?.rekorde?.ebene)?.mitGebiet ?? false);

  protected readonly runden = RUNDEN;
  protected readonly anzahl = anzahl;
  protected readonly stand = rekordStand;
  protected readonly ergebnis = ergebnisText;
  /** Nur die letzte Antwort zählt, wenn jemand schnell hintereinander klickt. */
  private lauf = 0;

  protected datum(iso: string | null): string {
    return iso ? iso.split('-').reverse().join('.') : 'ohne Datum';
  }

  protected async gewaehltDateien(ev: Event): Promise<void> {
    const input = ev.target as HTMLInputElement;
    const dateien = Array.from(input.files ?? []);
    input.value = '';
    if (!dateien.length) return;
    this.zuruecksetzen();
    this.liest.set(true);
    try {
      const v = await firstValueFrom(this.api.pruefen(dateien));
      if (v.rekorde && !this.ebenen().length) this.ebenen.set((await firstValueFrom(this.rekordApi.auswahl())).ebenen);
      this.angaben.set(angabenAus(v));
      this.vorschau.set(v);
    } catch (e) {
      this.fehler.set(fehlertext(e));
    } finally {
      this.liest.set(false);
    }
  }

  protected zuruecksetzen(): void {
    this.lauf++;
    this.fehler.set(null);
    this.fertig.set(null);
    this.vorschau.set(null);
    this.angaben.set(null);
    this.bestaetigt.set(false);
    this.rechnet.set(false);
  }

  protected nameErgaenzen(alt: string, neu: string): void {
    this.aendern((a) => ({ ...a, namen: { ...a.namen, [alt]: neu } }));
  }

  protected gleichePerson(schluessel: string, gleich: boolean): void {
    this.aendern((a) => ({ ...a, neueSchuetzen: gleich ? a.neueSchuetzen.filter((s) => s !== schluessel) : [...a.neueSchuetzen, schluessel] }));
  }

  protected rekordAngabe(teil: Partial<AltRekordAngabe>): void {
    this.aendern((a) => ({ ...a, rekorde: a.rekorde && { ...a.rekorde, ...teil } }));
  }

  protected rekordWaehlen(z: AltRekordZeile, dabei: boolean): void {
    this.rekordAngabe({ auswahl: auswahlNach(this.vorschau()!.rekorde!.zeilen, z.nr, dabei) });
  }

  /** Wer die Runde wählt, hat die Frage beantwortet. */
  protected rekordRunde(z: AltRekordZeile, runde: string): void {
    this.rekordAngabe({
      runden: { ...this.angaben()!.rekorde!.runden, [z.nr]: runde as AltRekordZeile['runde'] },
      auswahl: auswahlNach(this.vorschau()!.rekorde!.zeilen, z.nr, true),
    });
  }

  protected alleFragenJa(): void {
    this.rekordAngabe({ auswahl: this.vorschau()!.rekorde!.zeilen.map((z) => z.nr) });
  }

  protected turnierAngabe(teil: Partial<AltTurnierAngabe>): void {
    this.aendern((a) => ({ ...a, turnier: a.turnier && { ...a.turnier, ...teil } }));
  }

  private async aendern(f: (a: AltAngaben) => AltAngaben): Promise<void> {
    const neu = f(this.angaben()!);
    this.angaben.set(neu);
    this.bestaetigt.set(false);
    const lauf = ++this.lauf;
    this.rechnet.set(true);
    try {
      const v = await firstValueFrom(this.api.vorschau(neu));
      if (lauf !== this.lauf) return;
      this.vorschau.set(v);
      this.fehler.set(null);
    } catch (e) {
      if (lauf === this.lauf) this.fehler.set(fehlertext(e));
    } finally {
      if (lauf === this.lauf) this.rechnet.set(false);
    }
  }

  protected berichtSpeichern(): void {
    const adresse = URL.createObjectURL(new Blob(['\uFEFF' + berichtText(this.vorschau()!)], { type: 'text/plain;charset=utf-8' }));
    const a = document.createElement('a');
    a.href = adresse;
    a.download = 'altes-apollon-bericht.txt';
    a.click();
    URL.revokeObjectURL(adresse);
  }

  protected async uebernehmen(): Promise<void> {
    this.fehler.set(null);
    this.speichert.set(true);
    try {
      const u = await firstValueFrom(this.api.uebernehmen(this.angaben()!));
      this.zuruecksetzen();
      this.fertig.set(u);
      window.scrollTo({ top: 0 });
    } catch (e) {
      this.fehler.set(fehlertext(e));
    } finally {
      this.speichert.set(false);
    }
  }
}
