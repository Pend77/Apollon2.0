package de.apollon.domain.regelwerk;

/**
 * Wann ein Ergebnis ein Rekord ist. Die Prüfung selbst folgt in Phase F.
 *
 * @param mindestensMehr     so viele Ringe mehr als der alte Rekord, 0 = Gleichstand reicht
 * @param xBeiVoll           bei voller Ringzahl zählen die X (WA Book 2, Art. 5)
 * @param gleichstandGemeinsam Gleichstand am selben Tag ergibt gemeinsame Halter
 * @param vorhanden          false, wenn das Regelwerk keine Rekorde regelt (DBSV)
 */
public record Rekordregel(int mindestensMehr, boolean xBeiVoll, boolean gleichstandGemeinsam, boolean vorhanden) {

    public static final Rekordregel KEINE = new Rekordregel(0, false, false, false);
}
