import { KlassenZaehler, TeilnehmerZeile } from '../../api/teilnehmer-api';
import { maennerFuer } from './mixed-teams';

describe('Mixed-Teams auf Antrag (04 Nr. 89)', () => {
  const klassen = [
    { nummer: 1, name: 'Recurve Herren', mixedgruppe: 'RECURVE|HERREN' },
    { nummer: 2, name: 'Recurve Damen', mixedgruppe: 'RECURVE|HERREN' },
    { nummer: 3, name: 'Recurve Master', mixedgruppe: 'RECURVE|MASTER' },
    { nummer: 4, name: 'Compound Herren', mixedgruppe: 'COMPOUND|HERREN' },
  ] as KlassenZaehler[];
  const x = (nachname: string, geschlecht: string, klasseNummer: number, verein: string | null) =>
    ({ nachname, geschlecht, klasseNummer, verein }) as TeilnehmerZeile;
  const frei = [
    x('Adam', 'MAENNLICH', 1, 'SV Süd'), x('Bert', 'MAENNLICH', 1, 'SV Nord'), x('Cem', 'MAENNLICH', 1, null),
    x('Dieter', 'MAENNLICH', 3, 'SV Nord'), x('Emil', 'MAENNLICH', 4, 'SV Nord'), x('Frida', 'WEIBLICH', 2, 'SV Nord'),
  ];
  const kurz = (frau: TeilnehmerZeile) => maennerFuer(frau, frei, klassen).map((g) => [g.titel, ...g.maenner.map((m) => m.nachname)]);

  it('zeigt alle passenden Männer, die aus dem Verein der Frau zuerst', () => {
    expect(kurz(x('Anna', 'WEIBLICH', 2, 'SV Nord'))).toEqual([['Aus ihrem Verein', 'Bert'], ['Andere', 'Adam', 'Cem']]);
  });

  it('findet auch zu einer Frau ohne Verein einen Partner', () => {
    expect(kurz(x('Anna', 'WEIBLICH', 2, null))).toEqual([['Andere', 'Adam', 'Bert', 'Cem']]);
  });
});
