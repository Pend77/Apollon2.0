/**
 * Kleine Umwandlung von Markdown in HTML für die Anleitungen (11 L6), ohne Bibliothek. Kann genau das, was die
 * Anleitungen nutzen: Überschriften, Absätze, Listen, Tabellen, Codeblöcke, Trennlinien, fett und Code im Text.
 * Alles wird vorher maskiert, Angular bereinigt das Ergebnis beim Einsetzen zusätzlich.
 */
export function markdownZuHtml(md: string): string {
  const zeilen = md.replace(/\r\n?/g, '\n').split('\n');
  const aus: string[] = [];
  let i = 0;
  while (i < zeilen.length) {
    const z = zeilen[i];
    if (z.startsWith('```')) {
      const code: string[] = [];
      i++;
      while (i < zeilen.length && !zeilen[i].startsWith('```')) code.push(maskiere(zeilen[i++]));
      i++;
      aus.push(`<pre><code>${code.join('\n')}</code></pre>`);
      continue;
    }
    const titel = /^(#{1,4}) (.*)$/.exec(z);
    if (titel) {
      const stufe = titel[1].length;
      aus.push(`<h${stufe}>${imText(titel[2])}</h${stufe}>`);
      i++;
      continue;
    }
    if (/^---+$/.test(z.trim())) {
      aus.push('<hr />');
      i++;
      continue;
    }
    if (z.startsWith('|')) {
      const tabelle: string[] = [];
      while (i < zeilen.length && zeilen[i].startsWith('|')) tabelle.push(zeilen[i++]);
      aus.push(tabelleZuHtml(tabelle));
      continue;
    }
    const liste = /^(\s*)([-*]|\d+\.) (.*)$/.exec(z);
    if (liste) {
      const nummeriert = /\d/.test(liste[2]);
      const punkte: string[] = [];
      while (i < zeilen.length) {
        const p = /^(\s*)([-*]|\d+\.) (.*)$/.exec(zeilen[i]);
        if (!p) break;
        punkte.push(`<li>${imText(p[3])}</li>`);
        i++;
      }
      const tag = nummeriert ? 'ol' : 'ul';
      aus.push(`<${tag}>${punkte.join('')}</${tag}>`);
      continue;
    }
    if (z.trim() === '') {
      i++;
      continue;
    }
    const absatz: string[] = [];
    while (i < zeilen.length && zeilen[i].trim() !== '' && !/^(#{1,4} |```|\||\s*([-*]|\d+\.) |---+$)/.test(zeilen[i])) {
      absatz.push(zeilen[i++]);
    }
    aus.push(`<p>${imText(absatz.join(' '))}</p>`);
  }
  return aus.join('\n');
}

/** Nur der Teil bis zur Überschrift, die mit {@code bis} beginnt, z. B. ohne „Teil 2: Für Entwickler“. */
export function teilBis(md: string, bis: string): string {
  const i = md.indexOf('\n' + bis);
  return i < 0 ? md : md.substring(0, i);
}

function tabelleZuHtml(zeilen: string[]): string {
  const zellen = (z: string) => z.trim().replace(/^\||\|$/g, '').split('|').map((c) => c.trim());
  const [kopf, , ...rumpf] = zeilen;
  const th = zellen(kopf).map((c) => `<th>${imText(c)}</th>`).join('');
  const tr = rumpf.map((z) => `<tr>${zellen(z).map((c) => `<td>${imText(c)}</td>`).join('')}</tr>`).join('');
  return `<table><thead><tr>${th}</tr></thead><tbody>${tr}</tbody></table>`;
}

function imText(t: string): string {
  return maskiere(t)
    .replace(/`([^`]+)`/g, '<code>$1</code>')
    .replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>');
}

function maskiere(t: string): string {
  return t.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}
