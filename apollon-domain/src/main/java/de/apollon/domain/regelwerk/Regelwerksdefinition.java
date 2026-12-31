package de.apollon.domain.regelwerk;

import de.apollon.domain.finale.Matchformat;
import de.apollon.domain.finale.Wettbewerb;
import de.apollon.domain.mannschaft.Mannschaftsregel;
import de.apollon.domain.model.Ebene;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.planung.Rundenvorgabe;
import de.apollon.domain.planung.Wettkampfvorgabe;
import de.apollon.domain.planung.Wettkampfvorgabe.Auflage;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Alle Regeln eines Regelwerks, die Apollon braucht (07 Aufgabe B1). Server und Oberfläche fragen nur diese
 * Schnittstelle, nie die DSB-Enums direkt. Klassen werden über {@link Klassenkennung} angesprochen.
 */
public interface Regelwerksdefinition {

    Regelwerk regelwerk();

    /** Alle Runden in der Reihenfolge für Wizard 1. */
    List<Runde> runden();

    default Runde runde(String schluessel) {
        return runden().stream().filter(r -> r.schluessel().equals(schluessel)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Die Runde " + schluessel + " gibt es bei "
                        + regelwerk().bezeichnung() + " nicht."));
    }

    /**
     * Runde, die an einem weiteren Tag folgt und mit dieser zusammengezählt wird (04 Nr. 52): Feld an zwei Tagen, beim DBSV
     * die 3D Jagdrunde nach der Waldrunde. Die Ergebnisse beider Runden werden mit {@code Ergebnis.plus} addiert, dann gilt
     * die Gleichstandsregel der zweiten Runde. Leer, wenn es das nicht gibt.
     */
    default Optional<Runde> zweiteRunde(Runde runde) {
        return "FELD".equals(runde.schluessel()) && regelwerk() != Regelwerk.IFAA ? Optional.of(runde) : Optional.empty();
    }

    /** Bogenklassen, die in dieser Runde ausgeschrieben werden. */
    List<Bogenklasse> bogenklassen(Runde runde);

    /**
     * Hinweis zu einer Bogenklasse in dieser Runde, z. B. WA Langbogen im Feld nur in Freizeitrunden. Sonst null.
     */
    default String hinweis(Runde runde, String bogenklasse) {
        return null;
    }

    /**
     * Klassen mit zu wenigen Meldungen bei einer Meisterschaft und was mit ihnen geschieht (DBSV WKO 1.11.2).
     * Leer, wenn das Regelwerk jede Klasse eröffnet.
     *
     * @param meldungen Meldungen je angebotener Klasse
     * @param regel     Mindestzahlen, vom Büro einstellbar (Landesverbände dürfen abweichen, WKO 1.10.3)
     */
    default java.util.List<Eroeffnungsvorschlag> klasseneroeffnung(Runde runde, java.util.Map<Klassenkennung, Integer> meldungen,
                                                                  Klasseneroeffnung regel) {
        return java.util.List.of();
    }

    /**
     * Wie lange nach dem ersten Aushang der Ergebnisliste Einspruch erhoben werden kann. Leer, wenn das Regelwerk
     * keine Frist auf die Liste schreibt.
     */
    default java.util.Optional<java.time.Duration> einspruchsfrist() {
        return java.util.Optional.empty();
    }

    /**
     * Wie lange die amtliche Ergebnisliste der Qualifikation aushängt, bevor Stechen, Los und Finale möglich sind
     * (04_Offene_Fragen Nr. 39). Das Büro kann sie je Turnier ändern. Ohne Regel im Regelwerk 15 Minuten.
     */
    default java.time.Duration aushangfrist() {
        return java.time.Duration.ofMinutes(15);
    }

    /**
     * true, wenn Meisterschaften nach diesem Regelwerk Schützen an die nächste Meisterschaft weitermelden (07 E1).
     * Beim DFBV entscheidet das Limit nur über den Meistertitel (DFBV Sportordnung 2, 07 B6), dort gibt es keine Weitermeldung.
     */
    default boolean weitermeldung() {
        return true;
    }

    /**
     * Wer das Stechen eines Finalmatches gewinnt (07 D3). Standard: die Summe der Stechpfeile, dann der Pfeil näher am
     * Zentrum (DSB SpO 6.4.3.2 und 6.5.3.3.8).
     */
    default de.apollon.domain.finale.Stechregel stechregel(Runde runde, de.apollon.domain.finale.Wettbewerb wettbewerb) {
        return de.apollon.domain.finale.Stechregel.SUMME_NAEHER;
    }

    /** Welche Summe bei einem Summenfehler auf dem Papierzettel gilt (07 D1). Standard ist die niedrigere. */
    default de.apollon.domain.zettel.Zettelregel zettelregel(Runde runde) {
        return de.apollon.domain.zettel.Zettelregel.NIEDRIGERE_SUMME;
    }

    /**
     * Schlüssel der Mannschaftsgruppe: Alle Schützen einer Mannschaft brauchen denselben. Standard ist dieselbe
     * Wettkampfklasse (DSB SpO 0.7.2.2).
     */
    default String mannschaftsgruppe(Runde runde, Klassenkennung k, boolean meisterschaft) {
        return k.bogenklasse() + "|" + k.altersgruppe() + "|" + k.geschlecht();
    }

    /** Meldung, wenn eine Mannschaft Schützen verschiedener Gruppen enthält. */
    default String mannschaftsgruppeFehler(Runde runde) {
        return "Alle Schützen müssen in derselben Wettkampfklasse starten oder in Klassen, die in Station 1 zusammengelegt sind (SpO 0.7.2.2).";
    }

    /**
     * Pflöcke, die das Büro einer Klasse geben kann, für die das Regelwerk keinen nennt (04 Nr. 68). Leer, wenn die
     * Frage nicht vorkommt.
     */
    default List<Pflock> pflockWahl(Runde runde) {
        return List.of();
    }

    /** Pflock im Feld und im 3D, leer auf der Scheibe oder wenn das Regelwerk keine Pflöcke kennt. */
    default Optional<Pflock> pflock(Runde runde, Klassenkennung k) {
        return Optional.empty();
    }

    /** Alle Bogenklassen des Regelwerks über alle Runden. */
    List<Bogenklasse> bogenklassen();

    /**
     * Bogenklasse aus einem freien Text, etwa einer Importzeile (07 Aufgabe B2). Erst genau Schlüssel, Kürzel oder Name,
     * dann ein eindeutiger Namensanfang, zuletzt ein eindeutiger Anfangsbuchstabe (wie bisher "r" für Recurve).
     * Groß- und Kleinschreibung zählt nicht.
     */
    default Optional<Bogenklasse> bogenklasseAusText(String text) {
        if (text == null || text.isBlank()) return Optional.empty();
        String t = text.trim().toLowerCase(java.util.Locale.GERMAN);
        List<Bogenklasse> alle = bogenklassen();
        var genau = alle.stream().filter(b -> t.equals(b.schluessel().toLowerCase(java.util.Locale.GERMAN))
                || t.equals(b.kuerzel().toLowerCase(java.util.Locale.GERMAN))
                || t.equals(b.name().toLowerCase(java.util.Locale.GERMAN))).findFirst();
        if (genau.isPresent()) return genau;
        List<Bogenklasse> anfang = alle.stream()
                .filter(b -> b.name().toLowerCase(java.util.Locale.GERMAN).startsWith(t)).toList();
        if (anfang.size() == 1) return Optional.of(anfang.get(0));
        List<Bogenklasse> buchstabe = alle.stream()
                .filter(b -> Character.toLowerCase(b.name().charAt(0)) == t.charAt(0)).toList();
        return buchstabe.size() == 1 ? Optional.of(buchstabe.get(0)) : Optional.empty();
    }

    default Bogenklasse bogenklasse(String schluessel) {
        return bogenklassen().stream().filter(b -> b.schluessel().equals(schluessel)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Die Bogenklasse " + schluessel + " gibt es bei "
                        + regelwerk().bezeichnung() + " nicht."));
    }

    /** Alle Altersklassen. Die erste ist die allgemeine Klasse (Herren bzw. Damen). */
    List<Altersgruppe> altersgruppen();

    default Altersgruppe altersgruppe(String schluessel) {
        return altersgruppen().stream().filter(a -> a.schluessel().equals(schluessel)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Die Altersklasse " + schluessel + " gibt es bei "
                        + regelwerk().bezeichnung() + " nicht."));
    }

    /**
     * Altersklasse nach der Altersregel des Regelwerks.
     *
     * @param geburt             null = höchste Klasse (Herren bzw. Damen)
     * @param stichtag           erster Wettkampftag
     * @param folgendesSportjahr Klassen des folgenden Sportjahres (DSB SpO 0.1.5, DBSV WKO 1.9)
     */
    Altersgruppe altersgruppe(LocalDate geburt, LocalDate stichtag, boolean folgendesSportjahr);

    /** Ob das Alter zur gemeldeten Altersklasse passt. Ältere dürfen immer in die höchste Klasse. */
    boolean alterPasst(LocalDate geburt, LocalDate stichtag, boolean folgendesSportjahr, String altersgruppe);

    /**
     * Vorschlag aller Klassen für Wizard 1.
     *
     * @param ebene null ohne Meisterschaft
     */
    List<Wettkampfklasse> katalog(Runde runde, Ebene ebene);

    /** Name und Nummer einer Klasse. */
    Wettkampfklasse klasse(Runde runde, Klassenkennung k);

    /**
     * Klasse für einen Schützen in Wizard 2.
     *
     * @param hoehergemeldet Altersklasse aus einer Höhermeldung (nur DSB) oder null
     * @param angeboten      Klassen des Turniers
     */
    Klassenvorschlag klassenvorschlag(Runde runde, String bogenklasse, Geschlecht geschlecht, LocalDate geburt,
                                      LocalDate stichtag, boolean folgendesSportjahr, String hoehergemeldet,
                                      Set<Klassenkennung> angeboten);

    /** Altersklassen, in die ein Schütze dieser Altersklasse höher melden darf (DSB SpO 0.7.1.1), sonst leer. */
    List<String> hoehermeldungen(String eigeneAltersgruppe);

    /** Wählbare Auflagen, erste ist der Vorschlag. Leer, wenn es keine Wahl der Auflage gibt (Parcours). */
    List<Auflage> auflagen(Runde runde, Klassenkennung k, boolean meisterschaft);

    /** Entfernung und Auflage der Klasse, leer bei Parcours. */
    Optional<Wettkampfvorgabe> vorgabe(Runde runde, Klassenkennung k, boolean meisterschaft);

    /** Wer sich eine Scheibe bzw. Gruppe teilen darf: gleicher Schlüssel. */
    String einheit(Runde runde, Klassenkennung k, boolean meisterschaft, Auflage gewaehlt);

    /**
     * Was ein Schütze schießt.
     *
     * @param turnierDistanzen Distanzen laut Wizard 1
     * @param auflage          gewählte Auflage oder null für den Vorschlag
     */
    Rundenvorgabe rundenvorgabe(Runde runde, int turnierDistanzen, Klassenkennung k, boolean meisterschaft,
                                Auflage auflage);

    Gleichstandsregel gleichstand(Runde runde);

    /** Finale dieser Runde für Einzel, Mannschaft oder Mixed, leer wenn es keines gibt. */
    Optional<Finalregel> finale(Runde runde, Wettbewerb wettbewerb);

    /**
     * Gehört die Klasse zur Vorauswahl der Finalklassen? Vorgabe des Anwenders, keine Regel einer Sportordnung
     * (11 L2): nur Recurve und Compound der Erwachsenen.
     */
    default boolean finalVorauswahl(Klassenkennung k) {
        return false;
    }

    /**
     * Vorgeschlagene Obergrenze des Einzelfinales dieser Klasse in Wizard 1, 0 heißt kein Finale. Vorgabe des
     * Anwenders, keine Regel einer Sportordnung (11 L2): Recurve und Compound Herren 16, Damen 8, alle anderen
     * Klassen ohne Finale. Passt die Größe nicht zu den erlaubten (WA Feld und 3D nur 16 und 24), gilt die
     * kleinste erlaubte. Läuft das Finale über alle Bogenklassen (DBSV Parcours), bleibt der Vorschlag der Runde.
     */
    default int finalgroesseVorschlag(Runde runde, Klassenkennung k) {
        Optional<Finalregel> regel = finale(runde, Wettbewerb.EINZEL);
        if (regel.isEmpty()) return 0;
        Finalregel f = regel.get();
        if (f.art() == Finalregel.Art.DBSV_PARCOURS) return f.vorschlag();
        if (!finalVorauswahl(k)) return 0;
        int wunsch = k.geschlecht() == de.apollon.domain.model.Geschlecht.WEIBLICH ? 8 : 16;
        if (f.groessen().contains(wunsch)) return wunsch;
        return f.groessen().stream().mapToInt(Integer::intValue).min().orElse(wunsch);
    }

    /** Schießzeit je Passe für die Ausschreibung, leer wenn das Regelwerk sie nicht mit Fundstelle nennt (11 L3). */
    default Optional<Schiesszeit> schiesszeit(Runde runde) {
        return Optional.empty();
    }

    /** Einspruchsgebühr, wenn die Ausschreibung nichts anderes sagt, leer ohne Vorgabe (11 L3). */
    default Optional<java.math.BigDecimal> einspruchsgebuehr() {
        return Optional.empty();
    }

    /** Verweis für die Ausschreibung, z. B. „die Sportordnung des DSB in der jeweils gültigen Fassung“ (SpO 0.7.6.1 Nr. 9). */
    default String regelverweis() {
        return "die Regeln des Regelwerks in der jeweils gültigen Fassung";
    }

    /** Format der Matches einer Bogenklasse. */
    Matchformat matchformat(Runde runde, String bogenklasse, Wettbewerb wettbewerb);

    /** Vorschlag der Mannschaftsregel in Wizard 1. */
    Mannschaftsregel mannschaft(Runde runde, boolean meisterschaft);

    /**
     * Regel für gemeldete Mannschaften in dieser Runde. World Archery hat im Feld und 3D eine eigene (14 M19).
     *
     * @param gewaehlt Wahl aus Wizard 1, streng nach Sportordnung oder frei
     */
    default Mannschaftsregel mannschaftsregel(Runde runde, Mannschaftsregel gewaehlt) {
        return gewaehlt;
    }

    /**
     * Was an der Zusammensetzung einer Mannschaft nicht stimmt, über Verein und Gruppe hinaus. Gilt bei der strengen
     * Regel beim Melden und immer für den Einzug ins Mannschaftsfinale.
     */
    default java.util.List<String> pruefeMannschaft(Runde runde, java.util.List<Klassenkennung> mitglieder) {
        return java.util.List.of();
    }

    /**
     * Name der Mannschaftswertung, sonst der Name der Klasse.
     *
     * @param gruppe alle Klassen des Turniers, deren Schützen zusammen eine Mannschaft bilden dürfen
     */
    default String mannschaftsname(Runde runde, Klassenkennung k, String klassenname, java.util.Collection<Klassenkennung> gruppe) {
        return klassenname;
    }

    /** Schützen je Team im Finale, damit auch Pfeile im Stechen. */
    default int teamgroesse(Runde runde, Wettbewerb wettbewerb) {
        return de.apollon.domain.finale.Teamfinale.mitglieder(wettbewerb);
    }

    /** Mixed Mannschaft aus 5 Schützen verschiedener Klassen mit Multiplikator je Klasse (14 M19, DFBV 7.1.2). */
    default boolean mixedMannschaftZuFuenft() {
        return false;
    }

    /** Ab wie vielen Mannschaften einer Wertung geehrt wird. */
    default int ehrungAbMannschaften() {
        return 1;
    }

    /** true, wenn in diesem Turnier ein Limit für den Meistertitel gilt (14 M19). Nicht das Limit der Weitermeldung. */
    default boolean titellimit(Runde runde, Ebene ebene, boolean meisterschaft) {
        return false;
    }

    /** Ob das Limit für den Meistertitel in dieser Altersgruppe gilt. Nur gefragt, wenn {@link #titellimit} true ist. */
    default boolean titellimitGilt(String altersgruppe) {
        return true;
    }

    /** Ob der Erste einer Klasse den Titel bekommt. Nur gefragt, wenn {@link #titellimit} true ist. */
    default boolean titelVergeben(Runde runde, String altersgruppe, int starter, int ergebnis, Integer limit) {
        return true;
    }

    Klasseneroeffnung eroeffnung();

    Rekordregel rekorde();

    /**
     * Ob bei diesem Turnier ein Rekord dieser Ebene aufgestellt werden kann (07 Aufgabe F2). Ohne eigene Regel überall,
     * wo das Regelwerk Rekorde kennt. Welche Ebenen zählen, wählt W1.
     *
     * @param turnierEbene  Ebene der Meisterschaft, null ohne Meisterschaft
     * @param international internationales Turnier
     */
    default boolean rekordMoeglich(Runde runde, Ebene turnierEbene, boolean meisterschaft, boolean international,
                                   de.apollon.domain.rekord.Rekordebene rekordebene) {
        return rekorde().vorhanden();
    }

    /** Bögen, für die es Rekorde geben kann: alle, dazu eine eigene „Klasse“ für Mannschaften aus verschiedenen Bogenarten. */
    default List<Bogenklasse> rekordBogenklassen() {
        return bogenklassen();
    }

    /**
     * Klasse, in der der Rekord einer Mannschaft zählt, leer wenn es dafür keine Rekordklasse gibt. Ohne eigene Regel
     * die Klasse der Mannschaft, solange alle denselben Bogen schießen.
     */
    default Optional<Klassenkennung> rekordklasseMannschaft(Runde runde, Klassenkennung klasse) {
        return pruefeMannschaft(runde, List.of()).isEmpty() ? Optional.of(klasse) : Optional.empty();
    }

    /**
     * Klassen, deren Rekorde ein Schütze dieser Klasse zusätzlich aufstellen darf, z. B. Junioren in der
     * Herrenklasse (SpO 0.14). Ohne eigene Regel keine.
     */
    default List<Klassenkennung> rekordAuchIn(Klassenkennung klasse) {
        return List.of();
    }

    /**
     * Altersgruppen, in die ein Schütze ausweicht, wenn seine Klasse nicht ausgeschrieben ist, in dieser Reihenfolge
     * (DSB SpO 0.7.1.1, DBSV WKO 1.11.3). Leer, wenn das Regelwerk dazu nichts sagt.
     */
    default List<String> naechsthoehere(String altersgruppe) {
        return List.of();
    }

    /**
     * Altersgruppen, in die eine Klasse mit zu wenigen Meldungen wechselt, die nächsthöhere zuerst (04 Nr. 63). Leer,
     * wenn das Regelwerk für sie keine nennt. Bei World Archery und beim DFBV sind es die Klassen, in denen ein Schütze
     * starten darf. {@link #naechsthoehere} bleibt dort leer, damit die Weitermeldung alle Klassen zur Wahl stellt.
     */
    default List<String> aufstieg(String altersgruppe) {
        return naechsthoehere(altersgruppe);
    }

    /** Ob die Klassen des folgenden Sportjahres erlaubt sind. */
    boolean folgendesSportjahrErlaubt(Runde runde, Ebene ebene, LocalDate datum);

    /** Ob sie vorgeschlagen werden. */
    default boolean folgendesSportjahrVorschlagen(Runde runde, Ebene ebene, LocalDate datum) {
        return folgendesSportjahrErlaubt(runde, ebene, datum);
    }

    /** Sportjahr, nach dem die Klassen gelten. */
    default int sportjahr(LocalDate datum, boolean folgendesSportjahr) {
        return datum.getYear() + (folgendesSportjahr ? 1 : 0);
    }
}
