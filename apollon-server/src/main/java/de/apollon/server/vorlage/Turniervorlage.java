package de.apollon.server.vorlage;

import de.apollon.domain.model.Ebene;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.regelwerk.Pflock;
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
 * @param ausschreibung Anschrift, Gebühren und Texte der Ausschreibung ohne Meldeschluss (11 L3), fehlt in alten Vorlagen
 * @param nurMannschaften reines Mannschaftsturnier (07 H2), fehlt in alten Vorlagen
 * @param logo   Logo aus dem eigenen Stamm (14 M13), nie in der Datei für andere Vereine, dort wäre es ein fremdes
 * @param startgeldMannschaft Startgeld je Mannschaft (14 M10), fehlt in alten Vorlagen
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
                             de.apollon.domain.planung.Schiessleitung schiessleitung, Platzplanung plaetze,
                             de.apollon.server.ausschreibung.AusschreibungAngaben ausschreibung, boolean nurMannschaften,
                             Long logo, java.math.BigDecimal startgeldMannschaft) {

    public static final String ART = "apollon-turniervorlage";
    public static final int FORMAT = 1;

    /** Dieselbe Vorlage unter anderem Namen. */
    public Turniervorlage mitName(String neu) {
        return new Turniervorlage(art, format, neu, turniername, datum, regelwerk, runde, ort, veranstalter, distanzen,
                startgruppen, meisterschaft, finale, rekorde, mannschaften, ebene, international, aushangfrist,
                mannschaftsregel, vereinsmannschaften, eroeffnungMindestens, eroeffnungMindestensJugend, limitScheiben,
                limitJeScheibe, einladung, bankverbindung, startkarte, monitorTempo, monitorNaechste, klassen, rekordebenen,
                schiessleitung, plaetze, ausschreibung, nurMannschaften, logo, startgeldMannschaft);
    }

    /** Für die Datei an andere Vereine: Die Nummer des Logos gilt nur in der eigenen Datenbank. */
    public Turniervorlage ohneLogo() {
        return new Turniervorlage(art, format, name, turniername, datum, regelwerk, runde, ort, veranstalter, distanzen,
                startgruppen, meisterschaft, finale, rekorde, mannschaften, ebene, international, aushangfrist,
                mannschaftsregel, vereinsmannschaften, eroeffnungMindestens, eroeffnungMindestensJugend, limitScheiben,
                limitJeScheibe, einladung, bankverbindung, startkarte, monitorTempo, monitorNaechste, klassen, rekordebenen,
                schiessleitung, plaetze, ausschreibung, nurMannschaften, null, startgeldMannschaft);
    }

    /**
     * Scheiben und Plätze aus W1 (11 L1). Fehlt in Vorlagen von früher.
     *
     * @param scheiben           Scheiben für das ganze Turnier
     * @param mindestzahlKlasse  so viele Schützen braucht eine Klasse (04 Nr. 63)
     */
    public record Platzplanung(Integer scheiben, Integer schuetzenJeScheibe, Boolean plaetzeJeKlasse, Integer mindestzahlKlasse) {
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
     * @param plaetze     Plätze der Klasse (11 L1)
     * @param meldungen   so viele hatten gemeldet, Anteil für die Platzverteilung im nächsten Jahr (04 Nr. 62)
     * @param pflock      vom Büro festgelegter Pflock (04 Nr. 68), null = keiner
     * @param mannschaftIn Klasse, in deren Mannschaft diese schießt (14 M11), null = Vorschlag
     */
    public record KlasseVorlage(String bogenklasse, String altersgruppe, Geschlecht geschlecht, int finalgroesse,
                                Integer startgruppe, BigDecimal startgeld, Integer qualiRinge, Integer qualiAnzahl,
                                Integer limitScheiben, Integer zulassungRinge, Integer plaetze, Integer meldungen,
                                Pflock pflock, String weitermeldungAls, String mannschaftIn) {
    }
}
