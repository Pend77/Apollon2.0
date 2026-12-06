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
}
