import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom, Observable } from 'rxjs';
import { LigaApi, LigaMeldung, LigaUebersicht, MeldungAngabe } from '../api/liga-api';
import { SchuetzeZeile, StammpflegeApi } from '../api/stammpflege-api';
import { fehlertext } from '../api/turnier-api';
import { DsSchalter, DsSegment } from '../design/bausteine';
import { HilfeKnopf } from '../hilfe/hilfe-knopf';

/** Meldeliste einer Mannschaft. Hinweise warnen nur, gesperrt wird nichts (docs/19_Liga.md). */
@Component({
  selector: 'app-liga-mannschaft',
  imports: [HilfeKnopf, RouterLink, DsSchalter, DsSegment],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="ds" data-thema="hell">
      <div class="ds-seite">
        <a [routerLink]="['/liga', id()]" class="ds-zurueck"><span class="ds-icon i-zurueck" aria-hidden="true"></span>{{ daten()?.liga?.name ?? 'Liga' }}</a>
        @if (team(); as m) {
          <header class="ds-seitenkopf">
            <h1 class="ds-grosser-titel">{{ m.name }} <app-hilfe stelle="liga#liga-anlegen" /></h1>
            <p class="ds-unterzeile">@if (m.verein) {{{ m.verein }}, }Setzplatz {{ m.setzplatz }} zu Beginn der Saison</p>
          </header>
          @if (fehler(); as f) { <div class="ds-hinweis fehler ds-gruppe" role="alert"><span class="ds-icon i-info" aria-hidden="true"></span><p>{{ f }}</p></div> }
          @if (m.gestrichen) { <div class="ds-hinweis ds-gruppe"><span class="ds-icon i-info" aria-hidden="true"></span><p>Diese Mannschaft ist gestrichen: {{ m.gestrichen }}. Ihre Ergebnisse zählen nicht.</p></div> }

          <section class="ds-gruppe">
            <h2 class="ds-gruppe-titel">Meldeliste</h2>
            @if (m.meldungen.length) {
              <ul class="ds-liste">
                @for (x of m.meldungen; track x.id) {
                  <li>
                    <div class="ds-zeile">
                      @if (offen()) {
                        <input #nr class="ds-eingabe liga-nummer" type="number" min="1" max="9999" [value]="x.startnummer" [attr.aria-label]="'Startnummer, ' + x.vorname + ' ' + x.nachname" (change)="nummer(x, nr)" />
                      } @else { <span class="ds-pos liga-nummer" [attr.aria-label]="'Startnummer ' + x.startnummer">{{ x.startnummer }}</span> }
                      <span class="ds-zeile-text">
                        <span class="ds-ueberschrift">{{ x.vorname }} {{ x.nachname }}</span>
                        @if (x.gesperrt) { <span class="ds-fussnote">Disqualifiziert, darf nicht mehr eingesetzt werden</span> }
                        @for (h of x.hinweise; track h) { <span class="ds-fussnote liga-warnung">{{ h }}</span> }
                      </span>
                      @if (offen()) {
                        <input class="ds-eingabe liga-datum" type="date" [value]="x.gemeldetAm ?? ''" [attr.aria-label]="'Gemeldet am, ' + x.vorname + ' ' + x.nachname" (change)="aendern(x, { gemeldetAm: $any($event.target).value || null })" />
                        <span class="ds-wahl">
                          <button type="button" [attr.aria-pressed]="x.auslaender" title="Ausländer, höchstens einer je Match" (click)="aendern(x, { auslaender: !x.auslaender })">A</button>
                          @if (x.eingesetzt || x.gesperrt) { <button type="button" [attr.aria-pressed]="x.gesperrt" title="Für den Rest der Saison disqualifiziert" (click)="aendern(x, { gesperrt: !x.gesperrt })">Disq.</button> }
                        </span>
                        @if (!x.eingesetzt) { <button type="button" class="ds-knopf gefahr rund" [attr.aria-label]="x.vorname + ' ' + x.nachname + ' entfernen'" (click)="tun(api.meldungLoeschen(+id(), x.id))"><span class="ds-icon i-loeschen" aria-hidden="true"></span></button> }
                      } @else if (x.auslaender) { <span class="ds-plakette">A</span> }
                      <a class="ds-knopf schlicht rund" [href]="api.pdf(+id(), 'STARTNUMMERN', { meldung: x.id })" target="_blank" [attr.aria-label]="'Startnummer drucken, ' + x.vorname + ' ' + x.nachname" title="Startnummer drucken"><span class="ds-icon i-drucken" aria-hidden="true"></span></a>
                    </div>
                  </li>
                }
              </ul>
              <p class="ds-gruppe-fuss">Vorn steht die Startnummer, sie gilt die ganze Saison. „A“ steht für Ausländer.</p>
              <div class="ds-gruppe"><a class="ds-knopf getoent" [href]="api.pdf(+id(), 'STARTNUMMERN', { mannschaft: m.id })" target="_blank">Startnummern dieser Mannschaft drucken</a></div>
            } @else { <p class="ds-unterzeile">Noch niemand gemeldet.</p> }
          </section>

          @if (offen()) {
            <section class="ds-karte ds-stapel ds-gruppe">
              <h2 class="ds-titel-2">Wer kommt dazu?</h2>
              <div><ds-segment [optionen]="wege" beschriftung="Woher kommt der Schütze?" [(wert)]="weg" /></div>
              <div class="ds-reihe"><ds-schalter beschriftung="Ausländer" [(an)]="auslaender" /><span>Ausländer („A“)</span></div>
              @if (weg() === 'STAMM') {
                <label class="ds-feld"><span>Name oder Verein suchen</span>
                  <input class="ds-eingabe" type="search" [value]="suche()" autocomplete="off" (input)="suchen($any($event.target).value)" /></label>
                @if (treffer().length) {
                  <ul class="ds-liste liga-treffer">
                    @for (s of treffer(); track s.id) {
                      <li><button type="button" class="ds-zeile" [disabled]="gemeldet(s)" (click)="melden({ schuetzeId: s.id })">
                        <span class="ds-zeile-text"><span class="ds-ueberschrift">{{ s.vorname }} {{ s.nachname }}</span><span class="ds-unterzeile">{{ s.verein ?? 'ohne Verein' }}@if (gemeldet(s)) {, schon gemeldet}</span></span>
                        <span class="ds-icon i-plus" aria-hidden="true"></span></button></li>
                    }
                  </ul>
                } @else if (suche().trim().length > 1) { <p class="ds-unterzeile">Niemand gefunden. Unter „Neu eintragen“ geht es mit Namen.</p> }
              } @else {
                <label class="ds-feld"><span>Vorname</span><input #v class="ds-eingabe" type="text" /></label>
                <label class="ds-feld"><span>Nachname</span><input #n class="ds-eingabe" type="text" /></label>
                <label class="ds-feld"><span>Geburtsdatum (kann leer bleiben)</span><input #g class="ds-eingabe" type="date" /></label>
                <div><ds-segment [optionen]="geschlechter" beschriftung="Mann oder Frau?" [(wert)]="geschlecht" /></div>
                <div><button type="button" class="ds-knopf gefuellt" (click)="neu(v, n, g)">Eintragen</button></div>
              }
            </section>

            <section class="ds-gruppe">
              <h2 class="ds-gruppe-titel">Hört die Mannschaft auf?</h2>
              <ul class="ds-liste">
                @if (m.gestrichen) {
                  <li><button type="button" class="ds-zeile" (click)="tun(api.streichen(+id(), m.id, null))"><span class="ds-zeile-text">Streichung zurücknehmen</span></button></li>
                } @else {
                  <li><button type="button" class="ds-zeile" (click)="streichen('ausgetreten')"><span class="ds-zeile-text"><span class="liga-rot">Mannschaft ist ausgetreten</span></span></button></li>
                  <li><button type="button" class="ds-zeile" (click)="streichen('ausgeschlossen')"><span class="ds-zeile-text"><span class="liga-rot">Mannschaft ist ausgeschlossen</span>
                    <span class="ds-unterzeile">Nicht angetreten an {{ m.ausfaelle === 1 ? '1 Wettkampftag' : m.ausfaelle + ' Wettkampftagen' }}</span></span></button></li>
                }
              </ul>
              <p class="ds-gruppe-fuss">Alle Ergebnisse mit einer gestrichenen Mannschaft zählen nicht mehr. Das lässt sich zurücknehmen.</p>
            </section>
          }
        } @else if (fehler(); as f) { <div class="ds-hinweis fehler" role="alert"><p>{{ f }}</p></div> }
      </div>
    </div>
  `,
  styles: `.ds { min-height: 100vh; } .liga-warnung { color: var(--ds-orange); } .liga-rot { color: var(--ds-rot); } .liga-nummer { width: 84px; flex: none; font-variant-numeric: tabular-nums; } .liga-datum { width: 150px; padding: 0 var(--ds-2); }
    .liga-treffer { border: 1px solid var(--ds-trenner); } .ds-zeile { flex-wrap: wrap; } .ds-zeile-text { min-width: 160px; }`,
})
export class LigaMannschaftSeite {
  protected readonly api = inject(LigaApi);
  private readonly stamm = inject(StammpflegeApi);

  readonly id = input.required<string>();
  readonly mannschaft = input.required<string>();

  protected readonly daten = signal<LigaUebersicht | null>(null);
  protected readonly fehler = signal<string | null>(null);
  protected readonly team = computed(() => this.daten()?.mannschaften.find((m) => m.id === Number(this.mannschaft())) ?? null);
  protected readonly offen = computed(() => !!this.daten() && !this.daten()?.liga.abschluss);
  protected readonly weg = signal<'STAMM' | 'NEU'>('STAMM');
  protected readonly wege = [{ wert: 'STAMM' as const, text: 'Aus dem Schützenstamm' }, { wert: 'NEU' as const, text: 'Neu eintragen' }];
  protected readonly geschlecht = signal<'MAENNLICH' | 'WEIBLICH'>('MAENNLICH');
  protected readonly geschlechter = [{ wert: 'MAENNLICH' as const, text: 'Mann' }, { wert: 'WEIBLICH' as const, text: 'Frau' }];
  protected readonly auslaender = signal(false);
  protected readonly suche = signal('');
  protected readonly treffer = signal<SchuetzeZeile[]>([]);

  constructor() {
    effect(() => void this.tun(this.api.lesen(Number(this.id()))));
    // Vorschlag: wer zum Verein der Mannschaft gehört
    effect(() => {
      const v = this.team()?.vereinId;
      if (v != null && !this.suche()) void this.finden('', v);
    });
  }

  protected async tun(a: Observable<LigaUebersicht>): Promise<boolean> {
    try {
      this.daten.set(await firstValueFrom(a));
      this.fehler.set(null);
      return true;
    } catch (e) {
      this.fehler.set(fehlertext(e));
      return false;
    }
  }

  protected suchen(text: string): void {
    this.suche.set(text);
    const v = this.team()?.vereinId ?? null;
    if (text.trim().length > 1) void this.finden(text.trim(), null);
    else if (v != null) void this.finden('', v);
    else this.treffer.set([]);
  }

  private async finden(suche: string, verein: number | null): Promise<void> {
    try {
      const l = await firstValueFrom(this.stamm.schuetzen({ suche, verein, seitJahren: null, ausgeblendete: false }));
      if (this.suche().trim() === suche || !suche) this.treffer.set(l.schuetzen.slice(0, 20));
    } catch (e) {
      this.fehler.set(fehlertext(e));
    }
  }

  protected gemeldet(s: SchuetzeZeile): boolean {
    return !!this.team()?.meldungen.some((m) => m.schuetzeId === s.id);
  }

  protected async melden(a: Pick<MeldungAngabe, 'schuetzeId' | 'neu'>): Promise<boolean> {
    const ok = await this.tun(this.api.melden(Number(this.id()), Number(this.mannschaft()), { ...a, auslaender: this.auslaender(), gesperrt: false, gemeldetAm: null }));
    if (ok) this.auslaender.set(false);
    return ok;
  }

  protected async neu(v: HTMLInputElement, n: HTMLInputElement, g: HTMLInputElement): Promise<void> {
    const ok = await this.melden({ schuetzeId: null, neu: { vorname: v.value, nachname: n.value, geschlecht: this.geschlecht(), geburtsdatum: g.value || null } });
    if (!ok) return;
    v.value = n.value = g.value = '';
    v.focus();
  }

  protected aendern(m: LigaMeldung, a: Partial<MeldungAngabe>): void {
    void this.tun(this.api.meldungAendern(Number(this.id()), m.id, { schuetzeId: m.schuetzeId, auslaender: m.auslaender, gesperrt: m.gesperrt, gemeldetAm: m.gemeldetAm, ...a }));
  }

  protected async nummer(m: LigaMeldung, feld: HTMLInputElement): Promise<void> {
    // Eine abgelehnte Nummer soll nicht im Feld stehen bleiben
    const ok = !!feld.value && (await this.tun(this.api.meldungAendern(Number(this.id()), m.id, { schuetzeId: m.schuetzeId, auslaender: m.auslaender, gesperrt: m.gesperrt, gemeldetAm: m.gemeldetAm, startnummer: Number(feld.value) })));
    if (!ok) feld.value = String(m.startnummer);
  }

  protected streichen(grund: string): void {
    const t = this.team();
    if (t && confirm(`Soll „${t.name}“ gestrichen werden? Alle Ergebnisse mit dieser Mannschaft zählen dann nicht mehr.`)) void this.tun(this.api.streichen(Number(this.id()), t.id, grund));
  }
}
