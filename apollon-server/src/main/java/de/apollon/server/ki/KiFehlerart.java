package de.apollon.server.ki;

import java.io.IOException;
import java.net.ConnectException;
import java.net.UnknownHostException;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.nio.channels.UnresolvedAddressException;
import java.security.GeneralSecurityException;
import javax.net.ssl.SSLException;

/**
 * Warum die KI nicht helfen konnte, getrennt nach Ursachen (11 Aufgabe L4 Punkt 2). Vorher wurde jeder Netzfehler zu
 * „Braucht Internet“, so sahen Zertifikat, Namensauflösung und Proxy gleich aus, und fehlendes Guthaben erschien als
 * „hat nicht geantwortet“.
 * <p>
 * Zuordnung der HTTP-Codes nach der Dokumentation von Anthropic (platform.claude.com/docs/en/api/errors, gelesen am
 * 26.12.2026): 400 auch bei einem selbst gesetzten Ausgabenlimit, 402 Abrechnung, 403 keine Berechtigung, 404 Modell
 * unbekannt oder nicht freigeschaltet, 413 zu groß, 429 Ratenlimit oder mit {@code enforced_spend_limit_reached} die
 * monatliche Ausgabengrenze, 529 überlastet.
 */
public enum KiFehlerart {

    KEIN_NETZ("Der Laptop erreicht die KI nicht. Ist er mit dem Internet verbunden?"),
    NAME_NICHT_GEFUNDEN("Der Laptop findet die Adresse der KI nicht. Meist fehlt das Internet, zum Beispiel im WLAN am Turnier."),
    PROXY("Über den eingetragenen Proxy geht es nicht weiter. Bitte unter Einstellungen prüfen oder das Feld leeren."),
    ZERTIFIKAT("Die sichere Verbindung zur KI wird abgelehnt. Meist prüft ein Virenscanner oder das Firmennetz die Verbindung mit."),
    ZEITLIMIT("Die KI hat nicht rechtzeitig geantwortet."),
    SCHLUESSEL("Die KI nimmt den Schlüssel nicht an. Bitte unter Einstellungen neu einfügen. Es muss ein API-Schlüssel sein."),
    BERECHTIGUNG("Der Schlüssel hat dafür keine Berechtigung. Bitte beim Anbieter die Rechte des Schlüssels prüfen."),
    WORKSPACE("Der Schlüssel gilt für die ganze Organisation. Dann braucht Apollon die Workspace-ID, sie wird unter Einstellungen eingetragen. Oder beim Anbieter einen Schlüssel erstellen, der nur für einen Workspace gilt."),
    GUTHABEN("Beim Anbieter fehlt Guthaben oder eine gültige Zahlungsart."),
    AUSGABENGRENZE("Die monatliche Ausgabengrenze beim Anbieter ist erreicht."),
    ABGELEHNT("Die KI lehnt die Anfrage ab. Das kann ein selbst gesetztes Ausgabenlimit beim Anbieter sein oder an der Anfrage liegen. Unter Einstellungen zeigt „Verbindung testen“ den Grund."),
    MODELL("Das eingestellte Modell kennt die KI nicht. Bitte unter Einstellungen ein anderes wählen."),
    ZU_GROSS("Das Dokument ist zu groß für die KI. Bitte nur die nötigen Seiten einlesen."),
    UEBERLASTET("Die KI ist gerade überlastet. Bitte später noch einmal versuchen."),
    UNBEKANNT("Die KI hat nicht geantwortet.");

    private final String meldung;

    KiFehlerart(String meldung) {
        this.meldung = meldung;
    }

    /** Satz für die Oberfläche, ohne den Zusatz „Bitte von Hand eingeben“. */
    public String meldung() {
        return meldung;
    }

    /**
     * Wie {@link #ausAntwort(int, String)}, erkennt zusätzlich den fehlenden Workspace (11 L4 Mangel 9): Ohne eingetragenen
     * Workspace und mit 400, 401 oder 403, deren Meldung den Workspace nennt. Die Doku nennt den genauen Text nicht
     * (gelesen am 26.12.2026), deshalb nur das Stichwort. Ein Ausgabenlimit eines Workspace („spend“) bleibt ABGELEHNT.
     */
    public static KiFehlerart ausAntwort(int code, String fehlercode, String nachricht, boolean mitWorkspace) {
        String n = nachricht == null ? "" : nachricht.toLowerCase(java.util.Locale.ROOT);
        if (!mitWorkspace && (code == 400 || code == 401 || code == 403) && n.contains("workspace") && !n.contains("spend")) {
            return WORKSPACE;
        }
        return ausAntwort(code, fehlercode);
    }

    /** Ordnet einen HTTP-Code der Antwort zu. {@code fehlercode} ist {@code error.details.error_code}, darf null sein. */
    public static KiFehlerart ausAntwort(int code, String fehlercode) {
        return switch (code) {
            case 400 -> ABGELEHNT;
            case 401 -> SCHLUESSEL;
            case 402 -> GUTHABEN;
            case 403 -> BERECHTIGUNG;
            case 404 -> MODELL;
            case 407 -> PROXY;
            case 408, 504 -> ZEITLIMIT;
            case 413 -> ZU_GROSS;
            case 429 -> "enforced_spend_limit_reached".equals(fehlercode) ? AUSGABENGRENZE : UEBERLASTET;
            case 500, 502, 503, 529 -> UEBERLASTET;
            default -> UNBEKANNT;
        };
    }

    /**
     * Ordnet einen Fehler beim Verbindungsaufbau zu. Die Ursache steckt beim {@code HttpClient} oft erst in der Kette
     * der {@code getCause()}.
     *
     * @param mitProxy in den Einstellungen ist ein Proxy eingetragen
     */
    public static KiFehlerart ausAusnahme(Throwable ex, boolean mitProxy) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof SSLException || t instanceof GeneralSecurityException) return ZERTIFIKAT;
        }
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof UnknownHostException || t instanceof UnresolvedAddressException) {
                return mitProxy ? PROXY : NAME_NICHT_GEFUNDEN;
            }
        }
        for (Throwable t = ex; t != null; t = t.getCause()) {
            String text = t.getMessage();
            if (text != null && text.contains("407")) return PROXY;
        }
        if (ex instanceof HttpConnectTimeoutException || ex instanceof ConnectException) return mitProxy ? PROXY : KEIN_NETZ;
        if (ex instanceof HttpTimeoutException) return ZEITLIMIT;
        if (ex instanceof IOException) return mitProxy ? PROXY : KEIN_NETZ;
        return UNBEKANNT;
    }
}
