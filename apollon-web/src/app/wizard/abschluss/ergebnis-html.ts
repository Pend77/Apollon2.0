import { Ergebnisse } from '../../api/abschluss-api';

function esc(s: string | number | null | undefined): string {
  return String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]!);
}

function datum(iso: string): string {
  const [j, m, t] = iso.split('-');
  return `${t}.${m}.${j}`;
}

/**
 * Ergebnisliste als eigenständige HTML-Datei zum Veröffentlichen (W8 Schritt 3).
 * Datenschutz (docs/03_Architektur.md): nur Name, Verein, Klasse und Ergebnis, kein Geburtsdatum, keine Passnummer.
 */
export function ergebnisHtml(e: Ergebnisse): string {
  const teile: string[] = [];
  teile.push(`<!doctype html><html lang="de"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">`);
  teile.push(`<title>${esc(e.gesamttitel)}</title><style>
body{font-family:system-ui,Segoe UI,Arial,sans-serif;max-width:900px;margin:2rem auto;padding:0 1rem;color:#1d2430}
h1{font-size:1.6rem}h2{font-size:1.15rem;margin-top:2rem;border-bottom:2px solid #1f5fae}
table{width:100%;border-collapse:collapse}th,td{text-align:left;padding:.3rem .4rem;border-bottom:1px solid #dde}
td.z,th.z{text-align:right;font-variant-numeric:tabular-nums}.s{text-decoration:line-through;color:#777}
</style></head><body>`);
  teile.push(`<h1>${esc(e.gesamttitel)}</h1><p>Ergebnisliste, ${esc(e.typBezeichnung)}, ${esc(datum(e.datum))}${e.ort ? ', ' + esc(e.ort) : ''}</p>`);
  if (e.ersteRunde) teile.push(`<p>Gesamtergebnis aus beiden Runden, zuerst stehen die Durchgänge aus ${esc(e.ersteRunde)}.</p>`);
  for (const k of e.klassen) {
    teile.push(`<h2>${esc(k.name)}</h2><table><thead><tr><th>Platz</th><th>Name</th><th>Verein</th><th class="z">Ringe</th>`
      + `<th class="z">${esc(e.zaehler1)}</th><th class="z">${esc(e.zaehler2)}</th>`
      + (e.zaehler3 ? `<th class="z">${esc(e.zaehler3)}</th>` : '') + '</tr></thead><tbody>');
    for (const z of k.zeilen) {
      teile.push(`<tr><td>${esc(z.platz)}</td><td>${esc(z.vorname)} ${esc(z.nachname)}</td><td>${esc(z.verein)}</td>`
        + `<td class="z">${z.vollstaendig ? esc(z.ringe) : ''}</td><td class="z">${z.vollstaendig ? esc(z.zaehler1) : ''}</td>`
        + `<td class="z">${z.vollstaendig ? esc(z.zaehler2) : ''}</td>`
        + (e.zaehler3 ? `<td class="z">${z.vollstaendig ? esc(z.zaehler3) : ''}</td>` : '') + '</tr>');
    }
    teile.push('</tbody></table>');
    if (k.ohneTitel) teile.push(`<p><small>${esc(k.ohneTitel)}</small></p>`);
  }
  for (const m of e.mannschaften) {
    teile.push(`<h2>Mannschaft ${esc(m.titel)}</h2><table><thead><tr><th>Platz</th><th>Mannschaft</th><th>Schützen</th><th class="z">Ringe</th></tr></thead><tbody>`);
    for (const z of m.zeilen) {
      const namen = z.mitglieder.map((x) => `<span${x.gestrichen ? ' class="s"' : ''}>${esc(x.name)} ${esc(x.ringe)}${x.rechnung ? ' ' + esc(x.rechnung) : ''}</span>`).join(', ');
      teile.push(`<tr><td>${esc(z.platz)}</td><td>${esc(z.name)}${z.vereinszusatz ? '<br><small>' + esc(z.vereinszusatz) + '</small>' : ''}</td><td>${namen}</td><td class="z">${z.geplatzt ? 'nicht gewertet' : esc(z.punkte ?? z.ringe)}</td></tr>`);
    }
    teile.push('</tbody></table>');
  }
  teile.push('<p><small>Erstellt mit Apollon Neu</small></p></body></html>');
  return teile.join('\n');
}
