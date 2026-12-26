import { markdownZuHtml, teilBis } from './markdown';

describe('Anleitung als HTML (11 L6)', () => {
  it('kennt Überschriften, Absätze, Listen, Tabellen und Code', () => {
    const html = markdownZuHtml([
      '# Titel',
      '',
      'Ein **wichtiger** Satz',
      'geht weiter mit `code`.',
      '',
      '1. eins',
      '2. zwei',
      '',
      '- a',
      '- b',
      '',
      '| Kopf | Zwei |',
      '|---|---|',
      '| x | **y** |',
      '',
      '```',
      'curl.exe -i https://x',
      '```',
      '',
      '---',
    ].join('\n'));
    expect(html).toContain('<h1>Titel</h1>');
    expect(html).toContain('<p>Ein <strong>wichtiger</strong> Satz geht weiter mit <code>code</code>.</p>');
    expect(html).toContain('<ol><li>eins</li><li>zwei</li></ol>');
    expect(html).toContain('<ul><li>a</li><li>b</li></ul>');
    expect(html).toContain('<thead><tr><th>Kopf</th><th>Zwei</th></tr></thead><tbody><tr><td>x</td><td><strong>y</strong></td></tr></tbody>');
    expect(html).toContain('<pre><code>curl.exe -i https://x</code></pre>');
    expect(html).toContain('<hr />');
  });

  it('maskiert HTML im Text', () => {
    expect(markdownZuHtml('Ein <script>alert(1)</script> Text')).toBe('<p>Ein &lt;script&gt;alert(1)&lt;/script&gt; Text</p>');
  });

  it('zeigt nur Teil 1', () => {
    expect(teilBis('# A\nx\n# Teil 2: Für Entwickler\ny', '# Teil 2')).toBe('# A\nx');
    expect(teilBis('# A', '# Teil 2')).toBe('# A');
  });
});
