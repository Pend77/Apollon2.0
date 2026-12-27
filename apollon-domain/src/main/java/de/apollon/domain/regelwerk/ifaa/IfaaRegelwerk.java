package de.apollon.domain.regelwerk.ifaa;

import de.apollon.domain.finale.Matchformat;
import de.apollon.domain.finale.Wettbewerb;
import de.apollon.domain.mannschaft.Mannschaftsregel;
import de.apollon.domain.model.Ebene;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.planung.Rundenvorgabe;
import de.apollon.domain.planung.Wettkampfvorgabe;
import de.apollon.domain.planung.Wettkampfvorgabe.Auflage;
import de.apollon.domain.regelwerk.Altersgruppe;
import de.apollon.domain.regelwerk.Bogenklasse;
import de.apollon.domain.regelwerk.Disziplin;
import de.apollon.domain.regelwerk.Eingabeart;
import de.apollon.domain.regelwerk.Entfernungseinheit;
import de.apollon.domain.regelwerk.Finalregel;
import de.apollon.domain.regelwerk.Gleichstandsregel;
import de.apollon.domain.regelwerk.Klasseneroeffnung;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Klassenvorschlag;
import de.apollon.domain.regelwerk.Pflock;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.regelwerk.Regelwerksdefinition;
import de.apollon.domain.regelwerk.Rekordregel;
import de.apollon.domain.regelwerk.Runde;
import de.apollon.domain.regelwerk.Wettkampfklasse;
import de.apollon.domain.wertung.Zonenwertung;

import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * IFAA nach der Sportordnung des DFBV, Fassung September 2026 (07 Aufgabe B6, Daten in docs/08_Regelwerke.md
 * Abschnitt 3, am PDF geprüft). Wo die SpO schweigt, gilt das IFAA Book of Rules 2021.
 * <p>
 * Annahmen, die die SpO nicht regelt:
 * <ul>
 *   <li>Hunter-Runde: Das Bild in 6.7.9.4 ist im PDF nicht lesbar, Werte aus dem IFAA Book of Rules (Kill 20, Vital 16,
 *   Wound 10).</li>
 *   <li>International Round: Pflöcke wie in der Feldrunde.</li>
 *   <li>Field Hunter mixed (6.7.6.8): Feld und Jagd sind ein Durchgang mit Pfeilwerten, die Tierbildziele der nächste
 *   mit Treffer nach Pfeil. Zweimal durchlaufen ergibt 4 Durchgänge. Gleichstand wie Feld und Jagd.</li>
 *   <li>Profis nur in den Freestyle-Stilen (FU, FS-R, FS-C) und ab 21.</li>
 *   <li>Flint und verkürzte Flint: angezeigt wird die längste Entfernung (30 yd bzw. 60 ft = 20 yd).</li>
 *   <li>Rekord: höher als der bisherige (8.3.5), Gleichstand reicht nicht.</li>
 * </ul>
 */
public final class IfaaRegelwerk implements Regelwerksdefinition {

    public static final IfaaRegelwerk INSTANZ = new IfaaRegelwerk();

    public static final String HALLE = "HALLE";
    public static final String FLINT = "FLINT";
    public static final String FLINT_KURZ = "FLINT_KURZ";
    public static final String FELD = "FELD";
    public static final String JAGD = "JAGD";
    public static final String TIERBILD = "TIERBILD";
    public static final String DREI_PFEIL = "DREI_PFEIL";
    public static final String HUNTER = "HUNTER";
    public static final String DOPPELHUNTER = "DOPPELHUNTER";
    public static final String FIELD_HUNTER = "FIELD_HUNTER";
    public static final String INTERNATIONAL = "INTERNATIONAL";

    public static final String LB = "LB";
    public static final String FU = "FU";
    public static final String FS_R = "FS_R";
    public static final String FS_C = "FS_C";
    public static final String BB_R = "BB_R";
    public static final String BB_C = "BB_C";
    public static final String BH_R = "BH_R";
    public static final String BH_C = "BH_C";
    public static final String BU = "BU";
    public static final String BL = "BL";
    public static final String HB = "HB";
    public static final String TRB = "TRB";

    public static final String ERWACHSENE = "ERWACHSENE";
    public static final String JUNGE_ERWACHSENE = "JUNGE_ERWACHSENE";
    public static final String JUNIOREN = "JUNIOREN";
    public static final String SCHUELER = "SCHUELER";
    public static final String JUNGE_SENIOREN = "JUNGE_SENIOREN";
    public static final String SENIOREN = "SENIOREN";
    public static final String PROFI = "PROFI";

    /** Werte auf Feld-, Jagd- und Flintauflagen (6.6.12, 6.7.3.3, 6.7.4.3). Die Mitte "5X" zählt 5 und als X. */
    static final List<String> WERTE_FELD = List.of("5X", "5", "4", "3", "M");
    /** Vollscheibe in der Halle (6.6.8.1): 5 bis 1, das blaue X liegt im inneren Ring. */
    static final List<String> WERTE_VOLL = List.of("5X", "5", "4", "3", "2", "1", "M");
    /** Spotscheibe (6.6.8.1, 6.6.12.1): 5 und 4. */
    static final List<String> WERTE_SPOT = List.of("5X", "5", "4", "M");
    /** Hunter-Runde (6.7.9, IFAA Book of Rules): ein Pfeil, Kill 20, Vital 16, Wound 10. */
    static final List<String> WERTE_HUNTER = List.of("20", "16", "10", "M");
    /** Doppelhunter (6.7.10): zwei Pfeile, beide zählen, Kill 10, Vital 8, Wound 5. */
    static final List<String> WERTE_DOPPELHUNTER = List.of("10", "8", "5", "M");

    private static final String HINWEIS_SPOT = "Auf der Spotscheibe zählt bei zwei Pfeilen in einem Spot der höhere nicht (DFBV 6.6.8.6). Das trägt der Schreiber so ein.";

    private static Runde runde(String s, String name, Disziplin d, Turniertyp t, int distanzen, int max, int pfeile, int passe,
                               Eingabeart art, int gruppeMax, String hinweis) {
        return new Runde(s, name, d, t, distanzen, max, pfeile, passe, Entfernungseinheit.YARD, art, 1, gruppeMax,
                t.maxScheibenProDurchgang(), false, hinweis);
    }

    /** DFBV 6.6 bis 6.8. Eine Distanz ist eine Runde der Halle bzw. eine Standardeinheit im Parcours. */
    private static final List<Runde> RUNDEN = List.of(
            runde(HALLE, "Halle (je Runde 6 Passen zu 5 Pfeilen)", Disziplin.SCHEIBE_HALLE, Turniertyp.HALLE, 2, 4, 30, 5,
                    Eingabeart.PFEILWERTE, 4, HINWEIS_SPOT),
            runde(FLINT, "Flint", Disziplin.SCHEIBE_HALLE, Turniertyp.HALLE, 2, 2, 28, 4, Eingabeart.PFEILWERTE, 2, null),
            runde(FLINT_KURZ, "Verkürzte Flint", Disziplin.SCHEIBE_HALLE, Turniertyp.HALLE, 2, 2, 28, 4,
                    Eingabeart.PFEILWERTE, 2, HINWEIS_SPOT),
            runde(FELD, "Feldrunde (14 Ziele je Einheit)", Disziplin.FELD, Turniertyp.FELD, 2, 2, 56, 4,
                    Eingabeart.PFEILWERTE, 4, null),
            runde(JAGD, "Jagdrunde (14 Ziele je Einheit)", Disziplin.FELD, Turniertyp.FELD, 2, 2, 56, 4,
                    Eingabeart.PFEILWERTE, 4, null),
            runde(TIERBILD, "Tierbildrunde bekannt (14 Ziele je Einheit)", Disziplin.FELD, Turniertyp.FELD, 2, 2, 14, 4,
                    Eingabeart.TREFFER_NACH_PFEIL, 4, null),
            runde(DREI_PFEIL, "3D Drei-Pfeil-Runde (14 Ziele je Einheit)", Disziplin.DREI_D, Turniertyp.DREI_D, 2, 2, 14, 4,
                    Eingabeart.TREFFER_NACH_PFEIL, 6, null),
            runde(HUNTER, "3D Hunter-Runde, ein Pfeil (14 Ziele je Einheit)", Disziplin.DREI_D, Turniertyp.DREI_D, 2, 2, 14, 1,
                    Eingabeart.PFEILWERTE, 6, null),
            runde(DOPPELHUNTER, "3D Doppelhunter, zwei Pfeile (14 Ziele je Einheit)", Disziplin.DREI_D, Turniertyp.DREI_D, 2, 2,
                    28, 2, Eingabeart.PFEILWERTE, 6, null),
            runde(FIELD_HUNTER, "Field Hunter mixed", Disziplin.FELD, Turniertyp.FELD, 4, 4, 32, 4, Eingabeart.PFEILWERTE, 4,
                    "Je Durchlauf erst die 8 Feld- und Jagdziele (1. und 3. Durchgang), dann die 4 Tierbildziele (2. und 4. Durchgang)."),
            runde(INTERNATIONAL, "International Round (10 Ziele je Einheit)", Disziplin.FELD, Turniertyp.FELD, 2, 2, 30, 3,
                    Eingabeart.PFEILWERTE, 4, null));

    /** DFBV 3: Stilarten mit Code. Visier haben FU, FS-R, FS-C, BU und BL. */
    private static final List<Bogenklasse> STILE = List.of(
            new Bogenklasse(LB, "0", "Longbow", "ohne Visier", false),
            new Bogenklasse(FU, "1", "Freestyle Unlimited", "mit Visier", true),
            new Bogenklasse(FS_R, "2", "Freestyle Limited Recurve", "mit Visier", true),
            new Bogenklasse(FS_C, "3", "Freestyle Limited Compound", "mit Visier", true),
            new Bogenklasse(BB_R, "4", "Barebow Recurve", "ohne Visier", false),
            new Bogenklasse(BB_C, "5", "Barebow Compound", "ohne Visier", false),
            new Bogenklasse(BH_R, "6", "Bowhunter Recurve", "ohne Visier", false),
            new Bogenklasse(BH_C, "7", "Bowhunter Compound", "ohne Visier", false),
            new Bogenklasse(BU, "8", "Bowhunter Unlimited", "mit Visier", true),
            new Bogenklasse(BL, "9", "Bowhunter Limited", "mit Visier", true),
            new Bogenklasse(HB, "A", "Historical Bow", "ohne Visier", false),
            new Bogenklasse(TRB, "B", "Traditioneller Recurvebogen", "ohne Visier", false));

    /** DFBV 4: vollendetes Lebensjahr am ersten Wettkampftag. Profis werden gewählt, nie nach dem Alter ermittelt. */
    private static final List<Altersgruppe> ALTERSGRUPPEN = List.of(
            new Altersgruppe(ERWACHSENE, "1", "Herren", "Damen", 21, 54, true, false),
            new Altersgruppe(JUNGE_ERWACHSENE, "3", "Junge Erwachsene Jungen", "Junge Erwachsene Mädchen", 17, 20, true, false),
            new Altersgruppe(JUNIOREN, "5", "Junioren Jungen", "Junioren Mädchen", 13, 16, true, false),
            new Altersgruppe(SCHUELER, "7", "Schüler Jungen", "Schüler Mädchen", 0, 12, true, false),
            new Altersgruppe(JUNGE_SENIOREN, "A", "Junge Senioren Herren", "Junge Senioren Damen", 55, 64, true, false),
            new Altersgruppe(SENIOREN, "C", "Senioren Herren", "Senioren Damen", 65, 150, true, false),
            new Altersgruppe(PROFI, "M", "Profis Herren", "Profis Damen", 21, 150, true, false));

    /** Code der Altersklasse für Männer und Frauen (DFBV 4.1 bis 4.7). */
    private static final Map<String, String[]> CODES = Map.of(
            ERWACHSENE, new String[]{"1", "2"},
            JUNGE_ERWACHSENE, new String[]{"3", "4"},
            JUNIOREN, new String[]{"5", "6"},
            SCHUELER, new String[]{"7", "8"},
            JUNGE_SENIOREN, new String[]{"A", "B"},
            SENIOREN, new String[]{"C", "D"},
            PROFI, new String[]{"M", "F"});

    private static final Set<String> FREESTYLE = Set.of(FU, FS_R, FS_C);
    private static final Set<String> JUGEND = Set.of(SCHUELER, JUNIOREN);

    private IfaaRegelwerk() {
    }

    @Override
    public Regelwerk regelwerk() {
        return Regelwerk.IFAA;
    }

    @Override
    public List<Runde> runden() {
        return RUNDEN;
    }

    @Override
    public List<Bogenklasse> bogenklassen(Runde runde) {
        return STILE;
    }

    @Override
    public List<Bogenklasse> bogenklassen() {
        return STILE;
    }

    @Override
    public List<Altersgruppe> altersgruppen() {
        return ALTERSGRUPPEN;
    }

    /** Vollendetes Lebensjahr am ersten Wettkampftag (DFBV 4), nicht das Sportjahr. */
    public static int alter(LocalDate geburt, LocalDate ersterTag) {
        return Period.between(geburt, ersterTag).getYears();
    }

    /** DFBV 4: nach dem Alter am ersten Wettkampftag. Das folgende Sportjahr gibt es nicht. */
    @Override
    public Altersgruppe altersgruppe(LocalDate geburt, LocalDate stichtag, boolean folgendesSportjahr) {
        if (geburt == null) return altersgruppe(ERWACHSENE);
        int alter = alter(geburt, stichtag);
        return ALTERSGRUPPEN.stream().filter(a -> !PROFI.equals(a.schluessel()) && a.passt(alter)).findFirst()
                .orElse(altersgruppe(ERWACHSENE));
    }

    /**
     * Klassen, die ein Schütze im Turnier wählen darf (DFBV 4.2 bis 4.6): Junge Erwachsene auch Erwachsene, Junioren
     * auch Junge Erwachsene oder Erwachsene, Junge Senioren auch Erwachsene, Senioren auch Junge Senioren oder
     * Erwachsene. Die Wahl gilt nur für dieses Turnier, die Entfernung richtet sich nach der gewählten Klasse.
     */
    public static List<String> wahl(String eigene) {
        return switch (eigene) {
            case JUNIOREN -> List.of(JUNIOREN, JUNGE_ERWACHSENE, ERWACHSENE);
            case JUNGE_ERWACHSENE -> List.of(JUNGE_ERWACHSENE, ERWACHSENE);
            case JUNGE_SENIOREN -> List.of(JUNGE_SENIOREN, ERWACHSENE);
            case SENIOREN -> List.of(SENIOREN, JUNGE_SENIOREN, ERWACHSENE);
            default -> List.of(eigene);
        };
    }

    /** Eigene Klasse, eine wählbare ältere (4.2 bis 4.6) oder Profi ab 21 (4.7, Annahme). */
    @Override
    public boolean alterPasst(LocalDate geburt, LocalDate stichtag, boolean folgendesSportjahr, String altersgruppe) {
        if (geburt == null) return true;
        if (PROFI.equals(altersgruppe)) return alter(geburt, stichtag) >= 21;
        return wahl(altersgruppe(geburt, stichtag, false).schluessel()).contains(altersgruppe);
    }

    /** Alle Stilarten mit allen Altersklassen, Profis nur Freestyle (4.7.1.1). */
    @Override
    public List<Wettkampfklasse> katalog(Runde runde, Ebene ebene) {
        List<Wettkampfklasse> out = new ArrayList<>();
        for (Bogenklasse b : STILE) {
            for (Altersgruppe a : ALTERSGRUPPEN) {
                if (PROFI.equals(a.schluessel()) && !FREESTYLE.contains(b.schluessel())) continue;
                for (Geschlecht g : List.of(Geschlecht.MAENNLICH, Geschlecht.WEIBLICH)) {
                    out.add(klasse(runde, new Klassenkennung(b.schluessel(), a.schluessel(), g)));
                }
            }
        }
        return out;
    }

    /** DFBV 5.1: Wettbewerbsklasse ist Code der Stilart plus Code der Altersklasse, z. B. Longbow Herren "01". */
    @Override
    public Wettkampfklasse klasse(Runde runde, Klassenkennung k) {
        Bogenklasse b = bogenklasse(k.bogenklasse());
        Altersgruppe a = altersgruppe(k.altersgruppe());
        return new Wettkampfklasse(k, b.name() + " " + a.name(k.geschlecht()), b.kuerzel() + code(k));
    }

    /** Code der Altersklasse nach Geschlecht, z. B. Damen "2", Junge Senioren Herren "A". */
    public static String code(Klassenkennung k) {
        String[] c = CODES.get(k.altersgruppe());
        return k.geschlecht() == Geschlecht.WEIBLICH ? c[1] : c[0];
    }

    /** Klasse nach Alter, sonst die nächste wählbare ältere, die angeboten ist (4.2 bis 4.6). */
    @Override
    public Klassenvorschlag klassenvorschlag(Runde runde, String bogenklasse, Geschlecht geschlecht, LocalDate geburt,
                                             LocalDate stichtag, boolean folgendesSportjahr, String hoehergemeldet,
                                             Set<Klassenkennung> angeboten) {
        String ak = altersgruppe(geburt, stichtag, false).schluessel();
        Klassenkennung ermittelt = new Klassenkennung(bogenklasse, ak, geschlecht);
        for (String a : wahl(ak)) {
            Klassenkennung k = new Klassenkennung(bogenklasse, a, geschlecht);
            if (angeboten.contains(k)) return new Klassenvorschlag(ermittelt, Optional.of(k), !k.equals(ermittelt));
        }
        return new Klassenvorschlag(ermittelt, Optional.empty(), false);
    }

    /** DFBV 4.2 bis 4.6: die wählbaren Klassen außer der eigenen. Schüler und Profis haben keine. */
    @Override
    public List<String> aufstieg(String altersgruppe) {
        return wahl(altersgruppe).stream().filter(a -> !a.equals(altersgruppe)).toList();
    }

    /** Eine Höhermeldung wie beim DSB gibt es nicht, die Wahl der Klasse gilt je Turnier. */
    @Override
    public List<String> hoehermeldungen(String eigeneAltersgruppe) {
        return List.of();
    }

    /**
     * Halle: Vollscheibe oder Spotscheibe nach Wahl (6.6.5.3). Verkürzte Flint: Feldauflage oder 35er Spot (6.6.11.8).
     * Die erste ist die Vorgabe.
     */
    @Override
    public List<Auflage> auflagen(Runde runde, Klassenkennung k, boolean meisterschaft) {
        return switch (runde.schluessel()) {
            case HALLE -> List.of(Auflage.IFAA_VOLL, Auflage.IFAA_SPOT);
            case FLINT_KURZ -> List.of(feldauflage(k), Auflage.IFAA_SPOT_35);
            default -> List.of();
        };
    }

    private static Auflage feldauflage(Klassenkennung k) {
        return SCHUELER.equals(k.altersgruppe()) ? Auflage.IFAA_FELD_SCHUELER : Auflage.IFAA_FELD;
    }

    /**
     * Entfernung in Yards. Halle 20 yd, Schüler 10 yd (6.6.1.5). Flint 30 yd, verkürzte Flint 60 ft (Annahme: die
     * längste Entfernung). Leer im Parcours, dort gilt der Pflock.
     */
    @Override
    public Optional<Wettkampfvorgabe> vorgabe(Runde runde, Klassenkennung k, boolean meisterschaft) {
        int pfeile = runde.pfeileProDistanz() * runde.standardDistanzen();
        return switch (runde.schluessel()) {
            case HALLE -> Optional.of(new Wettkampfvorgabe(SCHUELER.equals(k.altersgruppe()) ? 10 : 20, Auflage.IFAA_VOLL,
                    pfeile, false));
            case FLINT -> Optional.of(new Wettkampfvorgabe(30, feldauflage(k), pfeile, false));
            case FLINT_KURZ -> Optional.of(new Wettkampfvorgabe(20, feldauflage(k), pfeile, false));
            default -> Optional.empty();
        };
    }

    /**
     * Pflöcke: Feld und Field Hunter mixed weiß (6.7.3.4, 6.7.6.8.2), Jagd rot (6.7.4.4), Tierbild und 3D gelb
     * (6.7.6.6, 6.7.8.2, 6.7.9.3, 6.7.10.5). Junioren blau, Schüler schwarz. International wie Feld (Annahme).
     */
    @Override
    public Optional<Pflock> pflock(Runde runde, Klassenkennung k) {
        if (!runde.parcours()) return Optional.empty();
        if (SCHUELER.equals(k.altersgruppe())) return Optional.of(Pflock.SCHWARZ);
        if (JUNIOREN.equals(k.altersgruppe())) return Optional.of(Pflock.BLAU);
        return Optional.of(switch (runde.schluessel()) {
            case JAGD -> Pflock.ROT;
            case FELD, FIELD_HUNTER, INTERNATIONAL -> Pflock.WEISS;
            default -> Pflock.GELB;
        });
    }

    /** Parcours: gleicher Pflock. Halle und Flint: gleiche Entfernung und Auflage. */
    @Override
    public String einheit(Runde runde, Klassenkennung k, boolean meisterschaft, Auflage gewaehlt) {
        Optional<Pflock> p = pflock(runde, k);
        if (p.isPresent()) return p.get().einheit();
        return vorgabe(runde, k, meisterschaft).orElseThrow().mitAuflage(gewaehlt).einheit();
    }

    @Override
    public Rundenvorgabe rundenvorgabe(Runde runde, int turnierDistanzen, Klassenkennung k, boolean meisterschaft,
                                       Auflage auflage) {
        Gleichstandsregel g = gleichstand(runde);
        int n = Math.max(1, Math.min(turnierDistanzen, runde.maxDistanzen()));
        return switch (runde.schluessel()) {
            case HALLE -> {
                Auflage a = auflage != null ? auflage : Auflage.IFAA_VOLL;
                yield pfeilwerte(30, n, 5, a == Auflage.IFAA_SPOT ? WERTE_SPOT : WERTE_VOLL, a, g);
            }
            case FLINT -> pfeilwerte(28, n, 4, WERTE_FELD, feldauflage(k), g);
            case FLINT_KURZ -> {
                Auflage a = auflage != null ? auflage : feldauflage(k);
                yield pfeilwerte(28, n, 4, a == Auflage.IFAA_SPOT_35 ? WERTE_SPOT : WERTE_FELD, a, g);
            }
            case FELD, JAGD -> pfeilwerte(56, n, 4, WERTE_FELD, null, g);
            case INTERNATIONAL -> pfeilwerte(30, n, 3, WERTE_FELD, null, g);
            case TIERBILD -> treffer(14, n, IfaaWertung.TIERBILD, g);
            case DREI_PFEIL -> treffer(14, n, IfaaWertung.DREI_PFEIL, g);
            case HUNTER -> pfeilwerte(14, n, 1, WERTE_HUNTER, null, g);
            case DOPPELHUNTER -> pfeilwerte(28, n, 2, WERTE_DOPPELHUNTER, null, g);
            case FIELD_HUNTER -> Rundenvorgabe.jeDistanz(n, List.of(
                    pfeilwerte(32, n, 4, WERTE_FELD, null, g), treffer(4, n, IfaaWertung.TIERBILD, g),
                    pfeilwerte(32, n, 4, WERTE_FELD, null, g), treffer(4, n, IfaaWertung.TIERBILD, g)));
            default -> throw new IllegalArgumentException("Die Runde " + runde.schluessel() + " gibt es bei IFAA nicht.");
        };
    }

    private static Rundenvorgabe pfeilwerte(int pfeile, int distanzen, int passe, List<String> werte, Auflage a,
                                            Gleichstandsregel g) {
        return new Rundenvorgabe(pfeile, distanzen, passe, werte, null, a, g, Eingabeart.PFEILWERTE, List.of());
    }

    private static Rundenvorgabe treffer(int ziele, int distanzen, Zonenwertung z, Gleichstandsregel g) {
        return new Rundenvorgabe(ziele, distanzen, 4, z.alleWerte(), null, null, g, Eingabeart.TREFFER_NACH_PFEIL, List.of(z));
    }

    /**
     * DFBV 7.1.4: Halle, Feld und Jagd erst Treffer, dann X, dann 5er. Bowhunter Treffer, Kill, Vital. Danach die
     * K.O.-Runde (7.2).
     */
    @Override
    public Gleichstandsregel gleichstand(Runde runde) {
        return switch (runde.schluessel()) {
            case TIERBILD -> IfaaWertung.GLEICHSTAND_TIERBILD;
            case DREI_PFEIL -> IfaaWertung.GLEICHSTAND_DREI_PFEIL;
            case HUNTER -> IfaaWertung.GLEICHSTAND_HUNTER;
            case DOPPELHUNTER -> IfaaWertung.GLEICHSTAND_DOPPELHUNTER;
            default -> IfaaWertung.GLEICHSTAND_SCHEIBE;
        };
    }

    /** Der DFBV kennt kein K.O.-Finale. Die K.O.-Runde löst nur Gleichstände (7.2). */
    @Override
    public Optional<Finalregel> finale(Runde runde, Wettbewerb wettbewerb) {
        return Optional.empty();
    }

    /** Wird nie gebraucht, weil es kein Finale gibt. */
    @Override
    public Matchformat matchformat(Runde runde, String bogenklasse, Wettbewerb wettbewerb) {
        return Matchformat.EINZEL_KUMULATIV;
    }

    /** Stilartmannschaft (7.1.3): 3 Schützen eines Vereins derselben Stilart, alle zählen. */
    @Override
    public Mannschaftsregel mannschaft(Runde runde, boolean meisterschaft) {
        return Mannschaftsregel.SPO;
    }

    /**
     * DFBV 7.1.3.3: Stilartmannschaften getrennt nach Geschlecht in zwei Altersstufen, Schüler und Junioren sowie
     * Junge Erwachsene bis Senioren. Profis zählen zu den Erwachsenen (Annahme).
     */
    @Override
    public String mannschaftsgruppe(Runde runde, Klassenkennung k, boolean meisterschaft) {
        return k.bogenklasse() + "|" + (JUGEND.contains(k.altersgruppe()) ? "JUGEND" : "ERWACHSENE") + "|" + k.geschlecht();
    }

    @Override
    public String mannschaftsgruppeFehler(Runde runde) {
        return "Alle Schützen brauchen dieselbe Stilart, dasselbe Geschlecht und dieselbe Altersstufe (Schüler und Junioren oder ab Junge Erwachsene, DFBV 7.1.3).";
    }

    /** DFBV 7.1.2: Mixed Mannschaft zu fünft. */
    @Override
    public boolean mixedMannschaftZuFuenft() {
        return true;
    }

    /** DFBV 8.2.2: Eine Ehrung findet erst bei mindestens zwei teilnehmenden Mannschaften statt. */
    @Override
    public int ehrungAbMannschaften() {
        return 2;
    }

    /** DFBV, Begriff „Limit“: nur bei der DM Halle und der DM Feld und Jagd. */
    @Override
    public boolean titellimit(Runde runde, Ebene ebene, boolean meisterschaft) {
        return meisterschaft && ebene == Ebene.DEUTSCH && IfaaMeistertitel.limitRunde(runde.schluessel());
    }

    /** DFBV 8.1.2: Ein Einzelstarter ohne Limit bekommt den Titel nicht. */
    @Override
    public boolean titelVergeben(Runde runde, String altersgruppe, int starter, int ergebnis, Integer limit) {
        return IfaaMeistertitel.medaille(runde.schluessel(), altersgruppe, starter, 1, ergebnis, limit).isPresent();
    }

    /** DFBV 8.1.2: Schüler brauchen kein Limit. */
    @Override
    public boolean titellimitGilt(String altersgruppe) {
        return !SCHUELER.equals(altersgruppe);
    }

    @Override
    public Klasseneroeffnung eroeffnung() {
        return Klasseneroeffnung.KEINE;
    }

    /** DFBV 8.3: Rekorde nur bei RM und DM Halle sowie Feld und Jagd, höher als der bisherige. */
    @Override
    public Rekordregel rekorde() {
        return new Rekordregel(1, false, false, true);
    }

    /**
     * DFBV 8.3: Rekorde nur bei Regional- und Deutschen Meisterschaften in der Halle sowie Feld und Jagd. Annahme: Die
     * Regionalmeisterschaft ist die Ebene Land, „Halle“ meint alle Hallenrunden (auch Flint).
     */
    @Override
    public boolean rekordMoeglich(Runde runde, Ebene turnierEbene, boolean meisterschaft, boolean international,
                                  de.apollon.domain.rekord.Rekordebene rekordebene) {
        boolean ebene = meisterschaft && (turnierEbene == Ebene.LAND || turnierEbene == Ebene.DEUTSCH);
        boolean rundeZaehlt = runde.disziplin() == Disziplin.SCHEIBE_HALLE || FELD.equals(runde.schluessel())
                || JAGD.equals(runde.schluessel());
        return ebene && rundeZaehlt;
    }

    /** Das Alter zählt am ersten Wettkampftag, ein folgendes Sportjahr gibt es nicht (DFBV 4). */
    @Override
    public boolean folgendesSportjahrErlaubt(Runde runde, Ebene ebene, LocalDate datum) {
        return false;
    }

    /** DFBV 9.6: Die Protestzeit endet eine Stunde nach Abgabe der letzten Score Karte. IFAA Art. 2 B ebenso eine Stunde. */
    @Override
    public java.time.Duration aushangfrist() {
        return java.time.Duration.ofMinutes(60);
    }

    /** Das Limit entscheidet beim DFBV nur über den Meistertitel (DFBV SpO 6.10, 07 E1 Punkt 5). */
    @Override
    public boolean weitermeldung() {
        return false;
    }

    /** Verweis für die Ausschreibung (11 L3). */
    @Override
    public String regelverweis() {
        return "die Sportordnung des DFBV und das Book of Rules der IFAA in der jeweils gültigen Fassung";
    }
}
