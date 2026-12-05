package de.apollon.domain.rekord;

import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Regelwerk;

import java.time.LocalDate;

/**
 * Ein Rekord im Stamm (07 Aufgabe F1). Er gilt für ein Regelwerk, eine Runde, eine Klasse, Einzel oder Mannschaft
 * und eine Ebene mit Gebiet.
 *
 * @param id            null, solange er nicht gespeichert ist
 * @param runde         Schlüssel der Runde im Regelwerk ({@link de.apollon.domain.regelwerk.Runde#schluessel()})
 * @param distanzen     Zahl der Durchgänge, z. B. 2 für 60 Pfeile Halle. null = gilt für jede Zahl
 * @param gebiet        z. B. „Kreis Musterstadt“, beim Verein der Verein, bei Deutschland und Welt null
 * @param inhaber       Name des Schützen oder der Mannschaft
 * @param inhaberVerein Verein des Inhabers
 * @param datum         Tag des Wettkampfs
 * @param gueltigAb     ab wann der Rekord gilt, null = ab dem Wettkampftag
 */
public record Rekord(Long id, Regelwerk regelwerk, String runde, Integer distanzen, Klassenkennung klasse,
                     boolean mannschaft, Rekordebene ebene, String gebiet, int ringe, String inhaber,
                     String inhaberVerein, String ort, LocalDate datum, LocalDate gueltigAb) {

    /** Alles, was zwei Rekorde vergleichbar macht. Das Gebiet ohne Groß- und Kleinschreibung und Leerzeichen. */
    public record Schluessel(Regelwerk regelwerk, String runde, Integer distanzen, Klassenkennung klasse,
                             boolean mannschaft, Rekordebene ebene, String gebiet) {
    }

    public Schluessel schluessel() {
        String g = gebiet == null || gebiet.isBlank() || !ebeneMitGebiet() ? null : Rekordliste.normal(gebiet);
        return new Schluessel(regelwerk, runde, distanzen, klasse, mannschaft, ebene, g);
    }

    private boolean ebeneMitGebiet() {
        return ebene.mitGebiet() || ebene == Rekordebene.VEREIN;
    }

    /** Ab wann der Rekord gilt. Ohne Angabe ab dem Wettkampftag, ohne beides ganz am Anfang. */
    public LocalDate ab() {
        return gueltigAb != null ? gueltigAb : datum != null ? datum : LocalDate.MIN;
    }
}
