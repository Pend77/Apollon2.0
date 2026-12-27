package de.apollon.domain.ausschreibung;

import de.apollon.domain.model.Ebene;
import de.apollon.domain.regelwerk.Schiesszeit;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Alles, was in eine Ausschreibung geht (11 L3, SpO 0.7.6.1). Namen, Geburtsdaten und Passnummern von Schützen
 * stehen hier bewusst nicht drin.
 *
 * @param ausrichter       ausschreibende Stelle, z. B. „BSC Hamm“
 * @param anschrift        Anschrift der ausschreibenden Stelle
 * @param ansprechpartner  Name, Telefon oder E-Mail
 * @param angesprochen     an wen sich die Ausschreibung wendet, null = Vorschlag aus der Ebene
 * @param sportstaette     Anschrift der Sportstätte
 * @param regelverweis     z. B. „die Sportordnung des Deutschen Schützenbundes in der jeweils gültigen Fassung“
 * @param schiesszeit      nur mit Fundstelle im Regelwerk, sonst null
 * @param einspruchsgebuehr Vorgabe des Regelwerks, wenn das Büro nichts einträgt
 * @param plaetzeGesamt    Plätze aus Scheiben (11 L1), null ohne Angabe
 * @param mannschaften     Text zur Mannschaftswertung oder null ohne Mannschaften
 */
public record Ausschreibungsdaten(String turniername, String regelwerk, String runde, boolean meisterschaft, Ebene ebene,
                                  String ausrichter, String anschrift, String ansprechpartner, String angesprochen,
                                  LocalDate datum, String ort, String sportstaette, List<Startgruppe> startgruppen,
                                  int durchgaenge, int pfeileJeDurchgang, int pfeileJePasse, Schiesszeit schiesszeit,
                                  List<Klasse> klassen, Integer plaetzeGesamt, boolean plaetzeJeKlasse, boolean finale,
                                  String mannschaften, BigDecimal startgeld, BigDecimal einspruchsgebuehr,
                                  BigDecimal einspruchsgebuehrVorgabe, BigDecimal ummeldegebuehr, LocalDate meldeschluss,
                                  String meldeweg, String bankverbindung, String auszeichnung, String vorbehalt,
                                  String einladung, String regelverweis) {

    public Ausschreibungsdaten {
        startgruppen = startgruppen == null ? List.of() : List.copyOf(startgruppen);
        klassen = klassen == null ? List.of() : List.copyOf(klassen);
    }

    /** Eine Startgruppe mit Tag und Uhrzeit (Uhrzeit darf fehlen) und den Klassen, die fest in ihr schießen. */
    public record Startgruppe(int nummer, LocalDate datum, LocalTime uhrzeit, List<String> klassen) {
        public Startgruppe {
            klassen = klassen == null ? List.of() : List.copyOf(klassen);
        }
    }

    /**
     * Eine ausgeschriebene Klasse.
     *
     * @param entfernung   z. B. „18 m“
     * @param auflage      z. B. „40 cm“
     * @param plaetze      Plätze (11 L1) oder null
     * @param limitRinge   bestätigtes Limit in Ringen für dieses Turnier oder null
     * @param finalgroesse Obergrenze des Finales, 0 = kein Finale
     */
    public record Klasse(String name, String entfernung, String auflage, Integer plaetze, Integer limitRinge,
                         int finalgroesse) {
    }
}
