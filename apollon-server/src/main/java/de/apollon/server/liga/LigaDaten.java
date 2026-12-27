package de.apollon.server.liga;

import de.apollon.domain.liga.Ausschreibung;
import de.apollon.domain.liga.Ligamatch;
import de.apollon.domain.liga.Ligamatch.Grund;
import de.apollon.domain.liga.Ligamatch.Wertung;
import de.apollon.domain.liga.Startnummern;
import de.apollon.domain.model.Geschlecht;

import java.time.LocalDate;
import java.util.List;

/** Was die Liga liest und anzeigt (docs/19_Liga.md). */
public final class LigaDaten {

    public enum Abschluss { REGULAER, ABBRUCH, GESTRICHEN }

    /** VORLAEUFIG = am Tablet zu Ende geschossen, der Zettel fehlt noch. GESTRICHEN = eine Mannschaft ist ausgeschieden. */
    public enum Status { SPIELFREI, OFFEN, LAEUFT, VORLAEUFIG, AMTLICH, GESTRICHEN }

    /**
     * @param saison Jahr, in dem die Saison beginnt, 2026 steht für 2026/27
     * @param pfeilwerte erlaubte Werte, danach richten sich die Tasten am Tablet
     */
    public record Kopf(long id, String name, int saison, String saisonText, String stufe, Ausschreibung ausschreibung,
                       Startnummern startnummern, String bogenklasse, String bogen, List<String> pfeilwerte,
                       Abschluss abschluss, int tage, int tageFertig, Integer laufenderTag, LocalDate naechstes) {
    }

    public record Meldung(long id, long schuetzeId, int startnummer, String vorname, String nachname, boolean auslaender,
                          boolean gesperrt, LocalDate gemeldetAm, boolean eingesetzt, List<String> hinweise) {
        public String name() { return vorname + " " + nachname; }
    }

    /**
     * @param nummer         bleibt die ganze Saison, danach richtet sich der Bereich der Startnummern
     * @param gestrichen     Grund, null wenn die Mannschaft dabei ist
     * @param ausfaelle      Wettkampftage, an denen sie nicht angetreten ist
     * @param ausschluss     true, wenn sie nach der Ligaordnung auszuschließen ist
     */
    public record Mannschaft(long id, String name, Long vereinId, String verein, int setzplatz, int nummer, Integer stechen,
                             String gestrichen, int ausfaelle, boolean ausschluss, List<Meldung> meldungen) {
    }

    /** @param gesetzt true, wenn es den Spielplan gibt */
    public record Tag(int nummer, LocalDate datum, String ort, String ausrichter, boolean gesetzt, int matches, int amtlich, boolean fertig) {
    }

    /** @param vorlaeufig true, wenn Matches ohne erfassten Zettel mitzählen */
    public record Zeile(Integer platz, long id, String name, int matches, int matchpunkte, int gegenMatchpunkte, int satzpunkte,
                        int gegenSatzpunkte, int differenz, boolean stechen, String gestrichen) {
    }

    public record Seite(long id, String name, int setzplatz) {
    }

    /** @param pfeileA sechs Pfeile durch Komma, null wenn nur die Summe eingegeben ist */
    public record Satz(int ringeA, int ringeB, int abzugA, int abzugB, List<String> pfeileA, List<String> pfeileB) {
        Ligamatch.Satz gewertet() { return new Ligamatch.Satz(ringeA, ringeB, abzugA, abzugB); }
    }

    /**
     * @param a        null, wenn der Setzplatz frei ist
     * @param saetze   geltende Sätze: vom Zettel, sonst vom Tablet
     * @param standJeSatz Satzpunkte nach jedem Satz, z. B. „4 : 2“
     */
    public record Begegnung(long id, int tag, int match, int scheibe, Seite a, Seite b, Wertung wertung, Grund grund,
                            List<Satz> saetze, Ligamatch.Stand stand, List<String> standJeSatz, Status status, long version) {
    }

    /** Ein Match mit allem, was zum Erfassen nötig ist. */
    public record Match(Begegnung begegnung, List<Satz> tablet, List<Meldung> meldelisteA, List<Meldung> meldelisteB,
                        List<Long> aufstellungA, List<Long> aufstellungB, List<String> hinweiseA, List<String> hinweiseB, Long naechstes) {
    }

    /** Dasselbe für das Tablet, nur mit den Namen der Aufstellung. */
    public record Tabletmatch(Begegnung begegnung, List<Satz> tablet, List<String> namenA, List<String> namenB,
                              List<String> pfeilwerte, String gesperrt) {
    }

    /** @param aufAbstieg Hinweis unter der Abschlusstabelle, sonst null */
    public record Uebersicht(Kopf liga, List<Mannschaft> mannschaften, List<Tag> tage, List<Zeile> tabelle, boolean vorlaeufig,
                             String aufAbstieg, List<String> hinweise) {
    }

    public record Wettkampftag(Kopf liga, Tag tag, List<Seite> setzliste, List<Begegnung> begegnungen, Integer aktuellesMatch,
                               List<String> hinweise) {
    }

    /** Für Fernseher und Handys: ohne Meldelisten. */
    public record Anzeige(Kopf liga, Tag tag, List<Zeile> tabelle, boolean vorlaeufig, List<Begegnung> begegnungen, Integer aktuellesMatch) {
    }

    // ---- Eingaben

    /** @param verein Name, wenn der Verein noch nicht im Stamm steht. Eine vereinId geht vor. */
    public record MannschaftAngabe(Long id, String name, Long vereinId, String verein, Integer setzplatz) {
    }

    public record TagAngabe(LocalDate datum, String ort, String ausrichter) {
    }

    /** @param startnummern nur beim Anlegen, danach stellt „Neu nummerieren“ um */
    public record Angaben(String name, Integer saison, String stufe, Ausschreibung ausschreibung, Startnummern startnummern, String bogenklasse, Long vorigeId,
                          List<MannschaftAngabe> mannschaften, List<TagAngabe> tage) {
    }

    /** Ein Schütze, der noch nicht im Stamm steht. */
    public record NeuerSchuetze(String vorname, String nachname, Geschlecht geschlecht, LocalDate geburtsdatum) {
    }

    /** @param startnummer null = nächste freie, beim Ändern bleibt sie */
    public record MeldungAngabe(Long schuetzeId, NeuerSchuetze neu, boolean auslaender, boolean gesperrt, LocalDate gemeldetAm, Integer startnummer) {
    }

    /** @param aufstellungA null = nicht ändern */
    public record MatchAngabe(Wertung wertung, Grund grund, List<Satz> saetze, List<Long> aufstellungA, List<Long> aufstellungB,
                              boolean amtlich, long version) {
    }

    public record TabletAngabe(List<Satz> saetze, long version) {
    }

    private LigaDaten() {
    }
}
