package de.apollon.server.ki;

import com.fasterxml.jackson.databind.JsonNode;

import java.net.http.HttpRequest;
import java.util.List;

/**
 * Was je Anbieter anders ist (11 Aufgabe L5 Punkt 1): Anfrage bauen, Antwort auslesen, Modelle auflisten, Fehler
 * zuordnen und Größengrenzen. Netz, Proxy, Zertifikate, Wiederholung und Log liegen einmal in {@link HttpKiDienst}.
 * Jede Antwort läuft danach durch {@link Schemapruefung}.
 */
interface KiAnbieter {

    /** Gleiche Vorgabe für alle Anbieter. */
    String SYSTEM = """
            Du liest Dokumente für Apollon, ein Programm zur Auswertung von Bogenturnieren in Deutschland.
            Übertrage nur, was im Dokument steht, und erfinde nichts. Fehlt ein Wert, setze null.
            Schreibe Namen, Vereine und Klassen genau so, wie sie im Dokument stehen.
            Zahlen schreibst du ohne Tausenderpunkt. Ein Datum schreibst du als JJJJ-MM-TT.""";

    Anbieter art();

    /** Anfrage zum Lesen eines Dokuments, mit Anmeldung, ohne Zeitlimit. */
    HttpRequest.Builder lesen(Zugang z, Dokument d, Zielschema ziel);

    /**
     * Der Text mit dem JSON aus der Antwort.
     *
     * @throws KiFehler bei Ablehnung oder wenn das Dokument zu lang war
     */
    String ergebnis(JsonNode antwort);

    /** Ohne Schlüssel: Jede Antwort heißt, dass Netz, Proxy und Zertifikat gehen. */
    HttpRequest.Builder erreichbar(Zugang z);

    /** Kleine Anfrage mit Schlüssel, die nichts kostet (Liste der Modelle). */
    HttpRequest.Builder modellliste(Zugang z);

    /** Fragt nach dem eingestellten Modell. 200 heißt, es ist da. */
    HttpRequest.Builder modell(Zugang z);

    /** Namen der Modelle aus der Antwort von {@link #modellliste}, für die Auswahl in den Einstellungen (L5 Punkt 4). */
    List<String> modelle(JsonNode liste);

    /** Code, Typ und Meldung aus einer Fehlerantwort. */
    Fehlerangaben fehler(JsonNode antwort);

    KiFehlerart art(int code, Fehlerangaben f, Zugang z);

    /** Grenzen der Schnittstelle in Bytes (L5 Punkt 10). */
    long hoechstensPdf();

    long hoechstensBild();

    /**
     * Zweiter Versuch, wenn der Anbieter die strukturierte Ausgabe ablehnt: das Schema steht dann im Text (11 L5 bei
     * „Andere“). null = kein zweiter Versuch.
     */
    default HttpRequest.Builder ohneStruktur(Zugang z, Dokument d, Zielschema ziel) {
        return null;
    }

    /** Heißt die Fehlerantwort, dass der Anbieter die strukturierte Ausgabe nicht kennt? */
    default boolean strukturAbgelehnt(int code, Fehlerangaben f) {
        return false;
    }

    /** {@link #modell} liefert die ganze Liste, ob das Modell darin steht, prüft der Dienst. */
    default boolean modellAusListe() {
        return false;
    }

    /** Zusatz zum Fehlertext im Verbindungstest, wenn der Schlüssel abgelehnt wird. */
    default String hinweisZumSchluessel(int code, Fehlerangaben f, Zugang z) {
        return "";
    }

    /**
     * @param typ        Typ oder Status des Fehlers, z. B. billing_error oder RESOURCE_EXHAUSTED
     * @param fehlercode genauerer Code, z. B. enforced_spend_limit_reached oder model_not_found
     * @param nachricht  Meldung des Anbieters, ohne Schlüssel
     */
    record Fehlerangaben(String typ, String fehlercode, String nachricht) {
        static final Fehlerangaben LEER = new Fehlerangaben(null, null, null);

        String klein() {
            return nachricht == null ? "" : nachricht.toLowerCase(java.util.Locale.ROOT);
        }
    }
}
