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
