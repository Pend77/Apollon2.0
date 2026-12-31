/**
 * Reihenfolge der Scheiben im Raster (13 B8): Steht die Schießleitung rechts, beginnt es mit der letzten Scheibe. Das Raster
 * läuft dann mit der Klasse `von-rechts` von rechts nach links, so liegt die letzte Scheibe wie auf dem Feld rechts.
 */
export function vonSchiessleitung<T>(scheiben: T[], leitung: 'LINKS' | 'RECHTS' | null | undefined): T[] {
  return leitung === 'RECHTS' ? [...scheiben].reverse() : scheiben;
}
