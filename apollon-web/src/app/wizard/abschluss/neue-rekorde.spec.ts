import { describe, expect, it } from 'vitest';
import { NeuerRekord } from '../../api/rekord-api';
import { datumText, vorauswahl } from './neue-rekorde';

function rekord(kennung: string, vorgeschlagen: boolean, uebernommen: boolean): NeuerRekord {
  return {
    kennung, ebene: 'Landesrekord', kuerzel: 'LR', gebiet: 'Westfalen', klasse: 'Recurve Herren', mannschaft: false,
    inhaber: kennung, verein: null, ringe: 285, bisherRinge: 280, bisherInhaber: 'Alt', bisherDatum: '2020-01-18',
    gleichstand: false, vorgeschlagen, hinweis: null, uebernommen,
  };
}

describe('Neue Rekorde (07 F3)', () => {
  it('wählt nur vorgeschlagene vor, die noch nicht im Stamm stehen', () => {
    const r = [rekord('a', true, false), rekord('b', false, false), rekord('c', true, true)];
    expect([...vorauswahl(r)]).toEqual(['a']);
  });

  it('zeigt das Datum deutsch', () => {
    expect(datumText('2020-01-18')).toBe('18.01.2020');
    expect(datumText(null)).toBe('');
  });
});
