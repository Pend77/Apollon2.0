package de.apollon.server.ki;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Liest Dokumente mit einer KI (07 Aufgabe I1). Apollon läuft vollständig ohne sie (04_Offene_Fragen Nr. 20). Die KI
 * schlägt nur vor: Wer {@link #lies} aufruft, zeigt das Ergebnis immer als Vorschau und speichert erst nach
 * Bestätigung. In der Wertung, im Stechen und im Finale gibt es keine KI (07 I2).
 */
public interface KiDienst {

    /**
     * Liest das Dokument nach dem Zielschema.
     *
     * @return Antwort, die zum Schema passt
     * @throws KiFehler wenn die KI nicht erreichbar ist, nicht antwortet oder die Antwort nicht zum Schema passt
     */
    JsonNode lies(Dokument dokument, Zielschema ziel);

    /**
     * Wie {@link #lies(Dokument, Zielschema)}, aber nur, wenn noch der Anbieter eingestellt ist, dem der Anwender
     * zugestimmt hat (11 L5 Punkt 5 und 6). Sonst {@link IllegalArgumentException} und nichts geht hinaus.
     */
    default JsonNode lies(Dokument dokument, Zielschema ziel, Anbieter zugestimmt) {
        KiStatus s = status();
        if (zugestimmt == null || s.anbieter() != zugestimmt) {
            throw new IllegalArgumentException("Inzwischen ist ein anderer Anbieter für die KI eingestellt. Bitte noch einmal bestätigen.");
        }
        return lies(dokument, ziel);
    }

    /** Text, wenn die Zustimmung einem anderen Anbieter galt als dem eingestellten. */
    static String anbieterGewechselt(Zugang z) {
        return "Inzwischen ist " + z.anbieter().anzeigename() + " für die KI eingestellt. Soll das Dokument dorthin gehen? Bitte noch einmal bestätigen.";
    }

    /** Modelle, die der Anbieter anbietet, null = der gewählte (11 L5 Punkt 4). Leer, wenn er nicht antwortet. */
    default java.util.List<String> modelle(Anbieter anbieter) {
        return java.util.List.of();
    }

    /** Wohin ein Dokument geht, für die Zustimmungsfrage, z. B. „an Anthropic“ (11 L5 Punkt 5). */
    default String ziel() {
        return "an die KI";
    }

    KiStatus status();

    /** Wie {@link #status()}, mit {@code neu} wird die KI sofort gefragt statt den gemerkten Status zu nehmen. */
    default KiStatus status(boolean neu) {
        return status();
    }

    /**
     * Prüft die Verbindung Schritt für Schritt und umgeht dabei den gemerkten Status (11 Aufgabe L4 Punkt 5). Der
     * letzte Schritt stellt eine kleine Testfrage und kostet beim Anbieter einen sehr kleinen Betrag.
     */
    default Verbindungstest verbindungTesten() {
        return new Verbindungstest(false, java.util.List.of(new Verbindungstest.Schritt(
                "Kann Apollon die Verbindung testen?", Verbindungstest.Ergebnis.NEIN, "Diese KI bietet keinen Test an.")));
    }
}
