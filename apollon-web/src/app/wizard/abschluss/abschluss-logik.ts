/** Was auf Siegerehrung und in Station 8 bei einer Klasse steht, deren Finale fehlt (14 M22 P1). */
export const FINALE_OFFEN = 'Das Finale ist nicht zu Ende geschossen. Es gelten die Plätze der Qualifikation.';

/**
 * Rückfrage vor dem Abschluss, null wenn nichts fehlt.
 *
 * @param offeneFinals Namen der Finals, die der Server als nicht fertig meldet
 */
export function abschlussFrage(fehlend: number, offeneFinals: string[]): string | null {
  const teile: string[] = [];
  if (fehlend) teile.push(fehlend === 1 ? 'Es fehlt noch 1 Ergebnis.' : `Es fehlen noch ${fehlend} Ergebnisse.`);
  if (offeneFinals.length) {
    teile.push(`Diese Finals sind nicht zu Ende geschossen:\n${offeneFinals.map((n) => `- ${n}`).join('\n')}\n`
      + 'Bei Siegerehrung und Urkunden gelten dort die Plätze der Qualifikation.');
  }
  return teile.length ? `${teile.join('\n\n')}\n\nTrotzdem abschließen?` : null;
}
