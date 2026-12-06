package de.apollon.server.vorlage;

import de.apollon.domain.model.Ebene;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.server.rekord.RekordpruefungService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Die Einstellungen eines Turniers aus W1 und den späteren Stationen, ohne Teilnehmer und Ergebnisse (07 Aufgabe G1).
 * So steht eine Vorlage in der Datenbank und in der Datei für andere Vereine. Schlüssel wie im Regelwerk, Tage der
 * Startgruppen relativ zum ersten Turniertag, damit die Vorlage für jedes Datum passt.
 *
 * @param art    immer {@link #ART}, erkennt die Datei
 * @param format Version des Aufbaus, heute {@link #FORMAT}
 * @param name   Name der Vorlage, z. B. „Kreismeisterschaft Halle“
 * @param datum  Tag des Turniers, aus dem die Vorlage stammt, nur für den Namensvorschlag
 */
public record Turniervorlage(String art, int format, String name, String turniername, LocalDate datum, Regelwerk regelwerk,
                             String runde, String ort, String veranstalter, int distanzen,
                             List<Startgruppe> startgruppen, boolean meisterschaft, boolean finale, boolean rekorde,
                             boolean mannschaften, Ebene ebene, boolean international, Integer aushangfrist,
                             String mannschaftsregel, boolean vereinsmannschaften, Integer eroeffnungMindestens,
                             Integer eroeffnungMindestensJugend, Integer limitScheiben, Integer limitJeScheibe,
                             String einladung, String bankverbindung, String startkarte, Integer monitorTempo,
                             Boolean monitorNaechste, List<KlasseVorlage> klassen,
                             List<RekordpruefungService.Angabe> rekordebenen,
                             de.apollon.domain.planung.Schiessleitung schiessleitung) {

    public static final String ART = "apollon-turniervorlage";
    public static final int FORMAT = 1;

    /** Dieselbe Vorlage unter anderem Namen. */
    public Turniervorlage mitName(String neu) {
        return new Turniervorlage(art, format, neu, turniername, datum, regelwerk, runde, ort, veranstalter, distanzen,
                startgruppen, meisterschaft, finale, rekorde, mannschaften, ebene, international, aushangfrist,
                mannschaftsregel, vereinsmannschaften, eroeffnungMindestens, eroeffnungMindestensJugend, limitScheiben,
                limitJeScheibe, einladung, bankverbindung, startkarte, monitorTempo, monitorNaechste, klassen, rekordebenen,
                schiessleitung);
    }

    /**
     * Eine Startgruppe.
     *
     * @param tag Tage nach dem ersten Turniertag, 0 = erster Tag
     */
    public record Startgruppe(int tag, LocalTime uhrzeit) {
    }

    /**
     * Eine Klasse mit allem, was W1 bis W8 je Klasse einstellen.
     *
     * @param startgruppe in welcher Startgruppe die Klasse schießt, null = frei
     */
    public record KlasseVorlage(String bogenklasse, String altersgruppe, Geschlecht geschlecht, int finalgroesse,
                                Integer startgruppe, BigDecimal startgeld, Integer qualiRinge, Integer qualiAnzahl,
                                Integer limitScheiben, Integer zulassungRinge) {
    }
}
