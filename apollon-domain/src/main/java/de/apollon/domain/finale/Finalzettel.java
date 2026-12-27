package de.apollon.domain.finale;

/**
 * Aufbau des gedruckten Schießzettels für ein Finalmatch (07_Neue_Anforderungen D2). Die Zahl der Zeilen und Felder
 * richtet sich nach dem Matchformat, nie fest nach Halle oder Freiluft.
 * <ul>
 *   <li>Satzsystem (SpO 6.4.3.2): je Satz die Pfeilfelder, Satzsumme, Satzpunkte und Stand der Satzpunkte.</li>
 *   <li>Kumulativ (SpO 6.4.3.2 Compound): je Passe die Pfeilfelder, Passensumme und laufende Summe.</li>
 *   <li>Mannschaft 6 und Mixed 4 Pfeile je Satz (SpO 6.5.3.3), mit einem Kürzelfeld je Pfeil, damit erkennbar ist,
 *       wer welchen Pfeil geschossen hat.</li>
 *   <li>WA Feld und 3D: 6 Ziele, in Halbfinale und Medaillenmatches 4 Ziele (Book 2, 4.5.2.5 und 4.5.2.6).</li>
 *   <li>DBSV Gesamtfinale: 4 Stände mit je einem Pfeil (WKO 7.5, 8.6, 9.5, 10.8).</li>
 * </ul>
 *
 * @param zeilenwort    „Satz“, „Passe“, „Ziel“ oder „Stand“
 * @param zeilen        Zahl der Zeilen je Seite des Matches
 * @param pfeileJeZeile Pfeilfelder je Zeile
 * @param satzsystem    true: Spalten Satzpunkte und Stand, sonst laufende Summe
 * @param kuerzel       true bei Mannschaft und Mixed: unter jedem Pfeil ein Feld für das Kürzel des Schützen
 * @param stechenPfeile Pfeile im Stechen je Seite: Einzel einer, Mannschaft einer je Mitglied (SpO 6.5.3.3.8)
 */
public record Finalzettel(String zeilenwort, int zeilen, int pfeileJeZeile, boolean satzsystem, boolean kuerzel,
                          int stechenPfeile) {

    /**
     * @param finalrunde true für Halbfinale, Finale und das Match um Platz 3 (dort schießen Feld und 3D bei
     *                   World Archery 4 statt 6 Ziele)
     */
    public static Finalzettel fuer(Matchformat f, boolean finalrunde, Wettbewerb w) {
        return fuer(f, finalrunde, w, Teamfinale.mitglieder(w));
    }

    /** @param teamgroesse Schützen je Team nach dem Regelwerk ({@code Regelwerksdefinition.teamgroesse}) */
    public static Finalzettel fuer(Matchformat f, boolean finalrunde, Wettbewerb w, int teamgroesse) {
        boolean team = w == Wettbewerb.MANNSCHAFT || w == Wettbewerb.MIXED;
        String wort = Matchwertung.wort(f);
        return new Finalzettel(wort, f.maxPassen(finalrunde), f.pfeileProPasse(), f.satzsystem(), team,
                team ? teamgroesse : 1);
    }

    /**
     * Wie viele Zettel je Match gedruckt werden. WA Book 3, 12.1.1: zwei Zettel je Match, einer davon darf
     * elektronisch sein. Wird nur auf Papier geschrieben, also zwei Exemplare, mit Tablet eines.
     */
    public static int exemplare(boolean nurPapier) {
        return nurPapier ? 2 : 1;
    }
}
