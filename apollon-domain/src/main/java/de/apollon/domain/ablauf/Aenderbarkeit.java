package de.apollon.domain.ablauf;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * Was an einem angelegten Turnier noch geändert werden darf (14 M3). Je Angabe gibt es entweder nichts zurück (erlaubt)
 * oder den Grund, warum nicht. Die Oberfläche zeigt den Grund, der Server lehnt damit ab. Keine Regel der SpO, sondern
 * Schutz vor Einstellungen, die zu vorhandenen Meldungen und Ergebnissen nicht mehr passen.
 */
public final class Aenderbarkeit {

    public enum Angabe {
        /** Name, Ort, Ausrichter, Einladung, Bankverbindung, Startkarte und Startgeld. */
        TEXTE,
        /** Erster Turniertag und Klassen des folgenden Sportjahres, beides bestimmt die Altersklassen. */
        DATUM,
        STARTZEITEN,
        SCHIESSLEITUNG,
        /** Scheiben, Schützen je Scheibe, Plätze je Klasse und Mindestzahl (11 L1). */
        SCHEIBEN,
        STARTGRUPPE_HINZUFUEGEN,
        KLASSE_HINZUFUEGEN,
        /** In welcher Startgruppe eine Klasse mit Teilnehmern schießt. */
        KLASSE_STARTGRUPPE,
        /** Ob es ein Finale gibt. Die Größe je Klasse sagt {@link #finalgroesse}. */
        FINALE,
        MANNSCHAFTEN,
        REKORDE,
        INTERNATIONAL,
        /** Regelwerk, Runde, Durchgänge je Startgruppe, Meisterschaft und Ebene. */
        GRUNDLAGEN
    }

    /**
     * Wo das Turnier steht.
     *
     * @param teilnehmer      Zahl der Meldungen, auch abgemeldete
     * @param ergebnisse      mindestens ein Ergebnis ist erfasst
     * @param finaleErstellt  mindestens ein Finalmatch ist erstellt
     * @param mannschaften    mindestens eine Mannschaft oder ein Mixed-Team ist gebildet
     */
    public record Lage(int teilnehmer, boolean ergebnisse, boolean finaleErstellt, boolean mannschaften) {
    }

    private static final String ERGEBNISSE = "Es sind schon Ergebnisse erfasst.";

    private Aenderbarkeit() {
    }

    /** @return leer, wenn die Angabe geändert werden darf, sonst der Grund in ganzen Sätzen */
    public static Optional<String> grund(Angabe a, Lage l) {
        return switch (a) {
            case TEXTE, STARTZEITEN, STARTGRUPPE_HINZUFUEGEN, KLASSE_HINZUFUEGEN, REKORDE, INTERNATIONAL -> Optional.empty();
            case DATUM -> wenn(l.ergebnisse(), ERGEBNISSE + " Der Turniertag bestimmt die Altersklassen und bleibt deshalb fest.");
            case SCHIESSLEITUNG -> wenn(l.ergebnisse(), ERGEBNISSE + " Die Seite der Schießleitung bleibt deshalb fest.");
            case SCHEIBEN -> wenn(l.ergebnisse(), ERGEBNISSE + " Scheiben und Plätze bleiben deshalb fest.");
            case KLASSE_STARTGRUPPE -> wenn(l.ergebnisse(), ERGEBNISSE + " Klassen mit Teilnehmern bleiben deshalb in ihrer Startgruppe.");
            case FINALE -> wenn(l.finaleErstellt(), "Ein Finale ist schon erstellt.");
            case MANNSCHAFTEN -> l.ergebnisse()
                    ? Optional.of(ERGEBNISSE + " Die Mannschaftswertung bleibt deshalb fest.")
                    : wenn(l.mannschaften(), "Es sind schon Mannschaften gebildet. Bitte zuerst in Station 2 auflösen.");
            case GRUNDLAGEN -> wenn(l.teilnehmer() > 0, "Es sind schon Teilnehmer gemeldet. Regelwerk, Runde, Durchgänge, "
                    + "Meisterschaft und Ebene lassen sich dann nicht mehr ändern.");
        };
    }

    /** Alle Gründe, nur für nicht änderbare Angaben. */
    public static Map<Angabe, String> gruende(Lage l) {
        Map<Angabe, String> m = new EnumMap<>(Angabe.class);
        for (Angabe a : Angabe.values()) grund(a, l).ifPresent(g -> m.put(a, g));
        return m;
    }

    /** Eine Klasse lässt sich nur entfernen, wenn niemand mehr zu ihr gehört. */
    public static Optional<String> klasseEntfernen(String klasse, int teilnehmer, int mannschaften) {
        if (teilnehmer > 0) {
            return Optional.of("In " + klasse + (teilnehmer == 1 ? " ist 1 Schütze" : " sind " + teilnehmer + " Schützen")
                    + " gemeldet. Bitte zuerst umsetzen oder löschen.");
        }
        return wenn(mannschaften > 0, "In " + klasse + " gibt es noch Mannschaften. Bitte zuerst auflösen.");
    }

    /**
     * Nur die letzte Startgruppe lässt sich entfernen, sonst verschöben sich die Nummern auf gedruckten Listen und QR-Codes.
     */
    public static Optional<String> startgruppeEntfernen(int nummer, int anzahl, int teilnehmer) {
        if (anzahl <= 1) return Optional.of("Ein Turnier braucht mindestens eine Startgruppe.");
        if (nummer != anzahl) return Optional.of("Es lässt sich nur die letzte Startgruppe entfernen.");
        return wenn(teilnehmer > 0, "In der " + nummer + ". Startgruppe " + (teilnehmer == 1 ? "ist 1 Schütze" : "sind "
                + teilnehmer + " Schützen") + " gemeldet. Bitte zuerst umsetzen oder löschen.");
    }

    /** Finalgröße einer Klasse, änderbar bis ihr Finale erstellt ist. */
    public static Optional<String> finalgroesse(String klasse, boolean finaleErstellt) {
        return wenn(finaleErstellt, "Das Finale von " + klasse + " ist schon erstellt.");
    }

    private static Optional<String> wenn(boolean gesperrt, String grund) {
        return gesperrt ? Optional.of(grund) : Optional.empty();
    }
}
