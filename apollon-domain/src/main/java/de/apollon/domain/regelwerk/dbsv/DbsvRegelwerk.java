package de.apollon.domain.regelwerk.dbsv;

import de.apollon.domain.finale.Finaltabelle;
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
import de.apollon.domain.regelwerk.Eroeffnungsvorschlag;
import de.apollon.domain.regelwerk.Finalregel;
import de.apollon.domain.regelwerk.Gleichstandsregel;
import de.apollon.domain.regelwerk.Gleichstandsregel.Anzahl;
import de.apollon.domain.regelwerk.Gleichstandsregel.Zaehler;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Wettkampfordnung des DBSV, Stand 2026-1 (07 Aufgabe B5). Werte und Fundstellen in docs/08_Regelwerke.md
 * Abschnitt 2.
 *
 * <p>Annahmen (auch in docs/fortschritt.md):
 * <ul>
 *   <li>144er Runde für U12 mit den vier Entfernungen des Zweitagesturniers, U10 mit den zwei Entfernungen des
 *       Eintagesturniers (Tabelle 3.1.1). Die erste Entfernung in Passen zu 3 Pfeilen, auch bei der halben Runde.</li>
 *   <li>900er Runde U10 und U12 wie U15 (Tabelle 6.1 nennt sie nicht).</li>
 *   <li>Pflock U10 Gelb (7.2.2 nennt U10 nicht, vom Anwender bestätigt, 04 Nr. 32). Wald und 3D mit den Pflöcken des Felds.</li>
 *   <li>FeWa: Apollon erfasst erst die 12 Feldziele (Durchgang 1), dann die 12 Waldziele (Durchgang 2).
 *       Gleichstand (9.4.5) mit drei Zählern: 5er und 6er, 6er, 15er. Die X der Waldziele zählt Apollon nicht,
 *       weil es nur drei Zähler gibt.</li>
 *   <li>Vorgeschaltete Meisterschaften im Feld, Wald und 3D (1.9) ab September, weil das Datum der letzten DM
 *       nicht feststeht.</li>
 *   <li>Wald in 2 Durchgängen zu 14 Ständen, 3D Waldrunde und Jagdrunde zu je 28 Tieren.</li>
 *   <li>Die Mindestzahl für die Jugend gilt auch für U10.</li>
 * </ul>
 */
public final class DbsvRegelwerk implements Regelwerksdefinition {

    public static final DbsvRegelwerk INSTANZ = new DbsvRegelwerk();

    public static final String R144 = "R144";
    public static final String R144_HALB = "R144_HALB";
    public static final String SHORT_METRIC = "SHORT_METRIC";
    public static final String R720 = "R720";
    public static final String R900 = "R900";
    public static final String HALLE_18 = "HALLE_18";
    public static final String HALLE_25 = "HALLE_25";
    public static final String FELD = "FELD";
    public static final String WALD = "WALD";
    public static final String FEWA = "FEWA";
    public static final String DREI_D = "DREI_D";
    /** Wald- und Jagdrunde an zwei Tagen (14 M20), zusammen wie {@link #DREI_D}. */
    public static final String DREI_D_WALD = "DREI_D_WALD";
    public static final String DREI_D_JAGD = "DREI_D_JAGD";

    public static final String RC = "RC";
    public static final String CU = "CU";
    public static final String CB = "CB";
    public static final String BB = "BB";
    public static final String JB = "JB";
    public static final String LB = "LB";
    public static final String PB = "PB";
    public static final String KB = "KB";

    public static final String ALLGEMEIN = "ALLGEMEIN";
    public static final String U10 = "U10";
    public static final String U12 = "U12";
    public static final String U15 = "U15";
    public static final String U18 = "U18";
    public static final String U21 = "U21";
    public static final String UE50 = "UE50";
    public static final String UE65 = "UE65";

    /** WKO 1.11.2: Klassen ab 5 Meldungen, U12 bis U21 ab 3, Mannschaftswertung ab 3 Mannschaften. */
    public static final Klasseneroeffnung EROEFFNUNG = new Klasseneroeffnung(5, 3, 3);

    private static final Set<String> MIT_VISIER = Set.of(RC, CU);
    private static final Set<String> JUNG = Set.of(U10, U12, U15);
    private static final Set<String> JUGEND = Set.of(U10, U12, U15, U18, U21);

    private static Runde scheibe(String s, String name, Disziplin d, Turniertyp t, int distanzen, int pfeile, int passe) {
        return new Runde(s, name, d, t, distanzen, distanzen, pfeile, passe, Entfernungseinheit.METER,
                Eingabeart.PFEILWERTE, 1, 4, t.maxScheibenProDurchgang(), true, null);
    }

    private static final List<Runde> RUNDEN = List.of(
            scheibe(R144, "144er Runde", Disziplin.SCHEIBE_FREI, Turniertyp.FREILUFT, 4, 36, 6),
            scheibe(R144_HALB, "Halbe 144er Runde", Disziplin.SCHEIBE_FREI, Turniertyp.FREILUFT, 4, 18, 6),
            scheibe(SHORT_METRIC, "Short Metric", Disziplin.SCHEIBE_FREI, Turniertyp.FREILUFT, 2, 36, 6),
            scheibe(R720, "720er Runde", Disziplin.SCHEIBE_FREI, Turniertyp.FREILUFT, 2, 36, 6),
            scheibe(R900, "900er Runde", Disziplin.SCHEIBE_FREI, Turniertyp.FREILUFT, 3, 30, 6),
            scheibe(HALLE_18, "Halle 18 m", Disziplin.SCHEIBE_HALLE, Turniertyp.HALLE, 2, 30, 3),
            scheibe(HALLE_25, "Halle 25 m", Disziplin.SCHEIBE_HALLE, Turniertyp.HALLE, 2, 30, 3),
            new Runde(FELD, "Feldrunde (24 Stände)", Disziplin.FELD, Turniertyp.FELD, 2, 2, 36, 3,
                    Entfernungseinheit.METER, Eingabeart.PFEILWERTE, 1, 4, Turniertyp.FELD.maxScheibenProDurchgang(), true, null),
            new Runde(WALD, "Waldrunde (28 Stände)", Disziplin.WALD, Turniertyp.DREI_D, 2, 2, 14, 4,
                    Entfernungseinheit.METER, Eingabeart.TREFFER_NACH_PFEIL, 1, 4, Turniertyp.DREI_D.maxScheibenProDurchgang(), true, null),
            new Runde(FEWA, "FeWa, Feld und Wald (24 Stände)", Disziplin.FELD, Turniertyp.FELD, 2, 2, 36, 3,
                    Entfernungseinheit.METER, Eingabeart.PFEILWERTE, 1, 4, Turniertyp.FELD.maxScheibenProDurchgang(), true,
                    "Erst die 12 Feldziele eingeben (1. Durchgang), dann die 12 Waldziele (2. Durchgang)."),
            new Runde(DREI_D, "3D Wald- und Jagdrunde", Disziplin.DREI_D, Turniertyp.DREI_D, 2, 2, 28, 4,
                    Entfernungseinheit.METER, Eingabeart.TREFFER_NACH_PFEIL, 1, 6, Turniertyp.DREI_D.maxScheibenProDurchgang(), true,
                    "1. Durchgang ist die Waldrunde, 2. Durchgang die Jagdrunde."),
            dreiDTag(DREI_D_WALD, "3D nur Waldrunde (erster von zwei Tagen)", "Die Jagdrunde am zweiten Tag wird in Station 8 angelegt. Beide Runden zählen dann zusammen."),
            dreiDTag(DREI_D_JAGD, "3D nur Jagdrunde (zweiter von zwei Tagen)", "Am besten in Station 8 der Waldrunde anlegen, dann zählen beide Runden zusammen."));

    private static Runde dreiDTag(String schluessel, String name, String hinweis) {
        return new Runde(schluessel, name, Disziplin.DREI_D, Turniertyp.DREI_D, 1, 1, 28, 4,
                Entfernungseinheit.METER, Eingabeart.TREFFER_NACH_PFEIL, 1, 6, Turniertyp.DREI_D.maxScheibenProDurchgang(), true, hinweis);
    }

    @Override
    public Optional<Runde> zweiteRunde(Runde runde) {
        return DREI_D_WALD.equals(runde.schluessel()) ? Optional.of(runde(DREI_D_JAGD)) : Regelwerksdefinition.super.zweiteRunde(runde);
    }

    /** WKO Teil 2. */
    private static final List<Bogenklasse> BOEGEN = List.of(
            new Bogenklasse(RC, "Rc", "Recurve", "mit Visier", true),
            new Bogenklasse(CU, "Cu", "Compound unlimited", "mit Visier", true),
            new Bogenklasse(CB, "Cb", "Compound blank", "ohne Visier", false),
            new Bogenklasse(BB, "Bb", "Blankbogen", "ohne Visier", false),
            new Bogenklasse(JB, "Jb", "Jagdbogen", "ohne Visier", false),
            new Bogenklasse(LB, "Lb", "Langbogen", "ohne Visier", false),
            new Bogenklasse(PB, "Pb", "Primitivbogen", "ohne Visier", false),
            new Bogenklasse(KB, "Kb", "Kompositbogen", "ohne Visier", false));

    /** WKO 1.11: Alter, das im Sportjahr vollendet wird. Ü35 gibt es nur im Bogenlaufen, das Apollon nicht kennt. */
    private static final List<Altersgruppe> ALTERSGRUPPEN = List.of(
            new Altersgruppe(ALLGEMEIN, "", "Herren", "Damen", 22, 50, true, false),
            new Altersgruppe(U21, "U21", "U21 männlich", "U21 weiblich", 19, 21, true, false),
            new Altersgruppe(U18, "U18", "U18 männlich", "U18 weiblich", 16, 18, true, false),
            new Altersgruppe(U15, "U15", "U15 männlich", "U15 weiblich", 13, 15, true, false),
            new Altersgruppe(U12, "U12", "U12 männlich", "U12 weiblich", 11, 12, true, false),
            new Altersgruppe(U10, "U10", "U10 männlich", "U10 weiblich", 0, 10, false, false),
            new Altersgruppe(UE50, "Ü50", "Ü50 männlich", "Ü50 weiblich", 51, 65, true, false),
            new Altersgruppe(UE65, "Ü65", "Ü65 männlich", "Ü65 weiblich", 66, 150, true, false));

    private DbsvRegelwerk() {
    }

    @Override
    public Regelwerk regelwerk() {
        return Regelwerk.DBSV;
    }

    @Override
    public List<Runde> runden() {
        return RUNDEN;
    }

    /** WKO 3.1 bis 10.1: alle Bogenklassen in allen Runden. */
    @Override
    public List<Bogenklasse> bogenklassen(Runde runde) {
        return BOEGEN;
    }

    @Override
    public List<Bogenklasse> bogenklassen() {
        return BOEGEN;
    }

    @Override
    public List<Altersgruppe> altersgruppen() {
        return ALTERSGRUPPEN;
    }

    /** WKO 1.11: Alter, das im Sportjahr vollendet wird. */
    @Override
    public Altersgruppe altersgruppe(LocalDate geburt, LocalDate stichtag, boolean folgendesSportjahr) {
        if (geburt == null) return altersgruppe(ALLGEMEIN);
        int alter = sportjahr(stichtag, folgendesSportjahr) - geburt.getYear();
        return ALTERSGRUPPEN.stream().filter(a -> a.passt(alter)).findFirst().orElse(altersgruppe(ALLGEMEIN));
    }

    /**
     * WKO 1.11.3: Ein Schütze darf auf Wunsch in einer höheren Klasse starten. Höchste Klasse ist Damen bzw. Herren,
     * abgestuft Ü50 und Ü65 bzw. U21, U18, U15, U12.
     */
    @Override
    public boolean alterPasst(LocalDate geburt, LocalDate stichtag, boolean folgendesSportjahr, String altersgruppe) {
        if (geburt == null) return true;
        return aufruecken(altersgruppe(geburt, stichtag, folgendesSportjahr).schluessel()).contains(altersgruppe);
    }

    /** Die eigene Klasse und alle höheren bis Damen bzw. Herren (WKO 1.11.3). */
    static List<String> aufruecken(String ak) {
        return switch (ak) {
            case U10 -> List.of(U10, U12, U15, U18, U21, ALLGEMEIN);
            case U12 -> List.of(U12, U15, U18, U21, ALLGEMEIN);
            case U15 -> List.of(U15, U18, U21, ALLGEMEIN);
            case U18 -> List.of(U18, U21, ALLGEMEIN);
            case U21 -> List.of(U21, ALLGEMEIN);
            case UE65 -> List.of(UE65, UE50, ALLGEMEIN);
            case UE50 -> List.of(UE50, ALLGEMEIN);
            default -> List.of(ALLGEMEIN);
        };
    }

    /** Alle Klassen. U10 nur bis zur Landesmeisterschaft (WKO 1.11). */
    @Override
    public List<Wettkampfklasse> katalog(Runde runde, Ebene ebene) {
        List<Wettkampfklasse> out = new ArrayList<>();
        for (Bogenklasse b : BOEGEN) {
            for (Altersgruppe a : ALTERSGRUPPEN) {
                if (!a.national() && ebene == Ebene.DEUTSCH) continue;
                for (Geschlecht g : List.of(Geschlecht.WEIBLICH, Geschlecht.MAENNLICH)) {
                    out.add(klasse(runde, new Klassenkennung(b.schluessel(), a.schluessel(), g)));
                }
            }
        }
        return out;
    }

    /** Kürzel wie in 07 Aufgabe B2.6: Rc-U15-w, Rc-D für Damen, Rc-H für Herren. */
    @Override
    public Wettkampfklasse klasse(Runde runde, Klassenkennung k) {
        Bogenklasse b = bogenklasse(k.bogenklasse());
        Altersgruppe a = altersgruppe(k.altersgruppe());
        boolean w = k.geschlecht() == Geschlecht.WEIBLICH;
        String nummer = ALLGEMEIN.equals(a.schluessel()) ? b.kuerzel() + "-" + (w ? "D" : "H")
                : b.kuerzel() + "-" + a.kuerzel() + "-" + (w ? "w" : "m");
        return new Wettkampfklasse(k, b.name() + " " + a.name(k.geschlecht()), nummer);
    }

    /** Klasse nach Alter, sonst die nächsthöhere angebotene (WKO 1.11.3). Eine Höhermeldung wie beim DSB gibt es nicht. */
    @Override
    public Klassenvorschlag klassenvorschlag(Runde runde, String bogenklasse, Geschlecht geschlecht, LocalDate geburt,
                                             LocalDate stichtag, boolean folgendesSportjahr, String hoehergemeldet,
                                             Set<Klassenkennung> angeboten) {
        String ak = altersgruppe(geburt, stichtag, folgendesSportjahr).schluessel();
        Klassenkennung ermittelt = new Klassenkennung(bogenklasse, ak, geschlecht);
        for (String a : aufruecken(ak)) {
            Klassenkennung k = new Klassenkennung(bogenklasse, a, geschlecht);
            if (angeboten.contains(k)) return new Klassenvorschlag(ermittelt, Optional.of(k), !k.equals(ermittelt));
        }
        return new Klassenvorschlag(ermittelt, Optional.empty(), false);
    }

    /** WKO 1.11.3: alle höheren Klassen bis Damen bzw. Herren. */
    @Override
    public List<String> naechsthoehere(String altersgruppe) {
        return aufruecken(altersgruppe).stream().filter(a -> !a.equals(altersgruppe)).toList();
    }

    @Override
    public List<String> hoehermeldungen(String eigeneAltersgruppe) {
        return List.of();
    }

    /**
     * Halle: Sonderscheibenbilder sind bei Meldefehlern und Nachrückern erlaubt (WKO 4.1.3.1), deshalb sind alle
     * Hallenauflagen wählbar, die Auflage der Tabelle steht vorn. Im Freien und im Parcours gibt es keine Wahl.
     */
    @Override
    public List<Auflage> auflagen(Runde runde, Klassenkennung k, boolean meisterschaft) {
        if (runde.disziplin() != Disziplin.SCHEIBE_HALLE) return List.of();
        Auflage standard = halle(k, HALLE_25.equals(runde.schluessel()));
        List<Auflage> out = new ArrayList<>(List.of(standard));
        for (Auflage a : List.of(Auflage.DREIFACH_VERTIKAL, Auflage.CM60_SPOT, Auflage.CM40, Auflage.CM60, Auflage.CM80, Auflage.CM122)) {
            if (a != standard) out.add(a);
        }
        return out;
    }

    /** Eine Entfernung einer Runde im Freien. */
    record Entfernung(int meter, Auflage auflage) {
    }

    /** Entfernungen der Klasse im Freien, die erste zuerst. Leer in der Halle und im Parcours. */
    static List<Entfernung> entfernungen(Runde runde, Klassenkennung k) {
        return switch (runde.schluessel()) {
            case R144, R144_HALB -> r144(k);
            case SHORT_METRIC -> r144(k).subList(0, 2);
            case R720 -> List.of(new Entfernung(r720(k), Auflage.CM122));
            case R900 -> r900(k).stream().map(m -> new Entfernung(m, Auflage.CM122)).toList();
            default -> List.of();
        };
    }

    private static Entfernung e(int m, Auflage a) {
        return new Entfernung(m, a);
    }

    /** WKO Tabelle 3.1.1. Der Spot ist die 80-cm-Auflage mit 10 bis 5 (wie die 6-Ring-Auflage). */
    static List<Entfernung> r144(Klassenkennung k) {
        Auflage spot = Auflage.CM80_6RING;
        Auflage a80 = Auflage.CM80;
        Auflage a122 = Auflage.CM122;
        String ak = k.altersgruppe();
        String b = k.bogenklasse();
        boolean w = k.geschlecht() == Geschlecht.WEIBLICH;
        if (U10.equals(ak)) return List.of(e(20, a80), e(20, a122));
        if (U12.equals(ak)) return List.of(e(20, a80), e(20, a80), e(30, a122), e(30, a122));
        if (MIT_VISIER.contains(b)) {
            if (U15.equals(ak) || (UE65.equals(ak) && w)) return List.of(e(20, spot), e(30, a80), e(40, a122), e(50, a122));
            if (U18.equals(ak) || (UE50.equals(ak) && w) || (UE65.equals(ak) && !w)) {
                return List.of(e(30, spot), e(40, a80), e(50, a122), e(60, a122));
            }
            if (ALLGEMEIN.equals(ak) && !w) return List.of(e(30, spot), e(50, a80), e(70, a122), e(90, a122));
            return List.of(e(30, spot), e(50, a80), e(60, a122), e(70, a122));
        }
        if (U15.equals(ak) || PB.equals(b) || KB.equals(b)) return List.of(e(20, a80), e(20, a80), e(30, a122), e(30, a122));
        return List.of(e(20, a80), e(30, a80), e(40, a122), e(50, a122));
    }

    /** WKO 5.1: 720er Runde auf 122 cm. */
    static int r720(Klassenkennung k) {
        String ak = k.altersgruppe();
        if (MIT_VISIER.contains(k.bogenklasse())) {
            return switch (ak) {
                case U10 -> 20;
                case U12 -> 30;
                case U15 -> 40;
                case U18, UE50 -> 60;
                case UE65 -> 50;
                default -> 70;
            };
        }
        if (U10.equals(ak) || U12.equals(ak)) return 20;
        if (U15.equals(ak) || PB.equals(k.bogenklasse()) || KB.equals(k.bogenklasse())) return 30;
        return 40;
    }

    /** WKO 6.1: 900er Runde auf 122 cm, U10 und U12 wie U15 (Annahme). */
    static List<Integer> r900(Klassenkennung k) {
        String b = k.bogenklasse();
        if (PB.equals(b) || KB.equals(b)) return List.of(30, 30, 20);
        if (MIT_VISIER.contains(b) && !JUNG.contains(k.altersgruppe())) return List.of(60, 50, 40);
        return List.of(40, 30, 20);
    }

    /** WKO 4.1: Hallenauflage für 18 m bzw. 25 m. */
    static Auflage halle(Klassenkennung k, boolean m25) {
        String ak = k.altersgruppe();
        String b = k.bogenklasse();
        boolean jung = U10.equals(ak) || U12.equals(ak);
        if (MIT_VISIER.contains(b)) {
            if (jung) return m25 ? Auflage.CM122 : Auflage.CM80;
            if (U15.equals(ak)) return m25 ? Auflage.CM80 : RC.equals(b) ? Auflage.CM60 : Auflage.CM60_SPOT;
            if (RC.equals(b) && (U18.equals(ak) || UE50.equals(ak) || UE65.equals(ak))) return m25 ? Auflage.CM60 : Auflage.CM40;
            return m25 ? Auflage.CM60_SPOT : Auflage.DREIFACH_VERTIKAL;
        }
        boolean blank = CB.equals(b) || BB.equals(b);
        if (jung || (U15.equals(ak) && !blank)) return m25 ? Auflage.CM122 : Auflage.CM80;
        if (U15.equals(ak) || !blank) return m25 ? Auflage.CM80 : Auflage.CM60;
        return m25 ? Auflage.CM60 : Auflage.CM40;
    }

    /** Erste Entfernung und Auflage, bei der Halle 18 oder 25 m. Leer im Parcours. */
    @Override
    public Optional<Wettkampfvorgabe> vorgabe(Runde runde, Klassenkennung k, boolean meisterschaft) {
        if (runde.disziplin() == Disziplin.SCHEIBE_HALLE) {
            boolean m25 = HALLE_25.equals(runde.schluessel());
            return Optional.of(new Wettkampfvorgabe(m25 ? 25 : 18, halle(k, m25), 60, false));
        }
        List<Entfernung> e = entfernungen(runde, k);
        if (e.isEmpty()) return Optional.empty();
        return Optional.of(new Wettkampfvorgabe(e.get(0).meter(), e.get(0).auflage(), e.size() * runde.pfeileProDistanz(), false));
    }

    /**
     * WKO 7.2.2 (am PDF geprüft): Rot Rc und Cu ab U21. Blau Rc und Cu U18, Cb, Bb, Jb, Lb ab U21. Weiß Cb, Bb, Jb,
     * Lb U18, Pb und Kb ab U18. Gelb alle U12 und U15, U10 ebenso (04 Nr. 32). Wald, FeWa (9.2.2) und 3D ebenso.
     */
    @Override
    public Optional<Pflock> pflock(Runde runde, Klassenkennung k) {
        if (!runde.parcours()) return Optional.empty();
        String ak = k.altersgruppe();
        String b = k.bogenklasse();
        if (JUNG.contains(ak)) return Optional.of(Pflock.GELB);
        boolean u18 = U18.equals(ak);
        if (MIT_VISIER.contains(b)) return Optional.of(u18 ? Pflock.BLAU : Pflock.ROT);
        if (PB.equals(b) || KB.equals(b)) return Optional.of(Pflock.WEISS);
        return Optional.of(u18 ? Pflock.WEISS : Pflock.BLAU);
    }

    /** Parcours: gleicher Pflock. Halle: gleiche Entfernung und Auflage. Im Freien: dieselben Entfernungen. */
    @Override
    public String einheit(Runde runde, Klassenkennung k, boolean meisterschaft, Auflage gewaehlt) {
        Optional<Pflock> p = pflock(runde, k);
        if (p.isPresent()) return p.get().einheit();
        if (runde.disziplin() == Disziplin.SCHEIBE_HALLE) {
            return vorgabe(runde, k, meisterschaft).orElseThrow().mitAuflage(gewaehlt).einheit();
        }
        return entfernungen(runde, k).stream().map(x -> x.meter() + "m" + x.auflage().name())
                .collect(Collectors.joining("|", runde.schluessel() + "|", ""));
    }

    @Override
    public Rundenvorgabe rundenvorgabe(Runde runde, int turnierDistanzen, Klassenkennung k, boolean meisterschaft,
                                       Auflage auflage) {
        Gleichstandsregel g = gleichstand(runde);
        return switch (runde.disziplin()) {
            case SCHEIBE_HALLE -> {
                Auflage a = auflage != null ? auflage : halle(k, HALLE_25.equals(runde.schluessel()));
                yield new Rundenvorgabe(30, Math.max(1, Math.min(turnierDistanzen, 2)), 3, werteHalle(a), null, a, g,
                        Eingabeart.PFEILWERTE, List.of());
            }
            case SCHEIBE_FREI -> {
                List<Entfernung> e = entfernungen(runde, k);
                int n = Math.max(1, Math.min(turnierDistanzen, e.size()));
                boolean erste3 = R144.equals(runde.schluessel()) || R144_HALB.equals(runde.schluessel());
                List<Rundenvorgabe> je = new ArrayList<>();
                for (int i = 0; i < n; i++) {
                    Auflage a = e.get(i).auflage();
                    je.add(new Rundenvorgabe(runde.pfeileProDistanz(), n, i == 0 && erste3 ? 3 : 6, werteFrei(a), null, a, g,
                            Eingabeart.PFEILWERTE, List.of()));
                }
                yield Rundenvorgabe.jeDistanz(n, je);
            }
            default -> parcours(runde, g);
        };
    }

    private static Rundenvorgabe parcours(Runde runde, Gleichstandsregel g) {
        return switch (runde.schluessel()) {
            case FELD -> feldziele(2, g);
            case WALD -> treffer(14, 2, DbsvWertung.WALD, g);
            case FEWA -> Rundenvorgabe.jeDistanz(2, List.of(feldziele(2, g), treffer(12, 2, DbsvWertung.WALD, g)));
            case DREI_D_WALD -> treffer(28, 1, DbsvWertung.DREI_D_WALD, g);
            case DREI_D_JAGD -> treffer(28, 1, DbsvWertung.DREI_D_JAGD, g);
            default -> Rundenvorgabe.jeDistanz(2, List.of(treffer(28, 2, DbsvWertung.DREI_D_WALD, g),
                    treffer(28, 2, DbsvWertung.DREI_D_JAGD, g)));
        };
    }

    /** WKO 7.4: 12 Stände zu 3 Pfeilen, 6 bis 1. */
    private static Rundenvorgabe feldziele(int distanzen, Gleichstandsregel g) {
        List<String> w = new ArrayList<>();
        for (int i = 6; i >= 1; i--) w.add(String.valueOf(i));
        w.add("M");
        return new Rundenvorgabe(36, distanzen, 3, w, null, null, g, Eingabeart.PFEILWERTE, List.of());
    }

    /** WKO 8.5, 9.4, 10.5: je Ziel der erste zählende Treffer nach der Zonentabelle. */
    private static Rundenvorgabe treffer(int ziele, int distanzen, Zonenwertung z, Gleichstandsregel g) {
        return new Rundenvorgabe(ziele, distanzen, 4, z.alleWerte(), null, null, g, Eingabeart.TREFFER_NACH_PFEIL, List.of(z));
    }

    /** WKO 4.3: 10 bis 1, auf dem 3er Spot und dem 60er Spot 10 bis 6. Kein X in der Halle. */
    private static List<String> werteHalle(Auflage a) {
        List<String> w = new ArrayList<>();
        int bis = a == Auflage.DREIFACH_VERTIKAL || a == Auflage.CM60_SPOT ? 6 : 1;
        for (int i = 10; i >= bis; i--) w.add(String.valueOf(i));
        w.add("M");
        return w;
    }

    /** WKO 3.3: X und 10 bis 1, auf dem Spot X und 10 bis 5. */
    private static List<String> werteFrei(Auflage a) {
        List<String> w = new ArrayList<>(List.of("X"));
        int bis = a == Auflage.CM80_6RING ? 5 : 1;
        for (int i = 10; i >= bis; i--) w.add(String.valueOf(i));
        w.add("M");
        return w;
    }

    /** FeWa (WKO 9.4.5): Feldziele 5er und 6er, dann 6er, dann 15er der Waldziele. Die X fehlen (Annahme). */
    public static final Gleichstandsregel GLEICHSTAND_FEWA = Gleichstandsregel.von(List.of(
            new Zaehler("5er und 6er", 1, new Anzahl(Set.of("5", "6"), 1)),
            new Zaehler("6er", 2, new Anzahl(Set.of("6"), 1)),
            new Zaehler("15er", 3, new Anzahl(Set.of("15", "15X"), 2))));

    /**
     * WKO 3.7, 5.7, 6.7: 10er einschließlich X, dann X. 4.7: 10er, dann 9er. 7.4.5: 5er und 6er, dann 6er.
     * 8.5.5: 15er einschließlich 15X, dann X. 10.7.4: Jagdrunde, dann 15er der Waldrunde. 9.4.5: FeWa.
     */
    @Override
    public Gleichstandsregel gleichstand(Runde runde) {
        return switch (runde.schluessel()) {
            case HALLE_18, HALLE_25 -> DbsvWertung.GLEICHSTAND_HALLE;
            case FELD -> DbsvWertung.GLEICHSTAND_FELD;
            case WALD -> DbsvWertung.GLEICHSTAND_WALD;
            case FEWA -> GLEICHSTAND_FEWA;
            case DREI_D -> DbsvWertung.GLEICHSTAND_3D;
            case DREI_D_WALD -> DbsvWertung.GLEICHSTAND_3D_WALD;
            case DREI_D_JAGD -> DbsvWertung.GLEICHSTAND_3D_JAGD;
            default -> DbsvWertung.GLEICHSTAND_SCHEIBE;
        };
    }

    /** Vorauswahl der Finalklassen: Rc und Cu Herren und Damen. Vorgabe des Anwenders, keine Regel der Sportordnung (11 L2). */
    @Override
    public boolean finalVorauswahl(Klassenkennung k) {
        return ALLGEMEIN.equals(k.altersgruppe()) && (RC.equals(k.bogenklasse()) || CU.equals(k.bogenklasse()));
    }

    /**
     * Scheibe und Halle (WKO 3.8, 4.8, 5.8, 6.8): Finale je Klasse wie beim DSB, Mannschaft ab 4 Mannschaften.
     * Parcours (7.5, 8.6, 9.5, 10.8): ein Finale der besten 16 über alle Bogenklassen ab U18 mit Bogenfaktor.
     */
    @Override
    public Optional<Finalregel> finale(Runde runde, Wettbewerb wettbewerb) {
        if (runde.parcours()) {
            return wettbewerb == Wettbewerb.EINZEL
                    ? Optional.of(new Finalregel(Finalregel.Art.DBSV_PARCOURS, List.of(4, 8, 16), DbsvFinale.GROESSE, 2))
                    : Optional.empty();
        }
        return switch (wettbewerb) {
            case EINZEL -> Optional.of(new Finalregel(Finalregel.Art.SETZLISTE, Finaltabelle.GROESSEN,
                    Finaltabelle.GROESSE_VORSCHLAG, 2));
            case MANNSCHAFT -> Optional.of(new Finalregel(Finalregel.Art.SETZLISTE, List.of(4, 8, 16), 16, 4));
            case MIXED, GESAMT -> Optional.empty();
        };
    }

    /**
     * Scheibe und Halle: Einzel im Satzsystem für alle Bogenklassen (Sieg bei 6), Mannschaft bis 4 Sätze (Sieg
     * bei 5). Parcours: 4 Pfeile, einer je Stand.
     */
    @Override
    public Matchformat matchformat(Runde runde, String bogenklasse, Wettbewerb wettbewerb) {
        if (runde.parcours()) return FELD.equals(runde.schluessel()) ? Matchformat.DBSV_FELD : Matchformat.DBSV_TIER;
        return wettbewerb == Wettbewerb.EINZEL ? Matchformat.EINZEL_SATZ : Matchformat.TEAM_SATZ;
    }

    /** WKO 1.13: 3 Schützen eines Vereins, gleiche Bogenklasse und Altersstufe. */
    @Override
    public Mannschaftsregel mannschaft(Runde runde, boolean meisterschaft) {
        return Mannschaftsregel.vonSchluessel(Mannschaftsregel.vorschlag(meisterschaft));
    }

    @Override
    public Klasseneroeffnung eroeffnung() {
        return EROEFFNUNG;
    }

    /**
     * WKO 1.11.2: Unter der Mindestzahl startet die Klasse in der nächsthöheren angebotenen Klasse, sonst in derselben
     * Altersklasse des anderen Geschlechts. Schießt die Zielklasse andere Entfernungen oder Auflagen, erhalten die
     * zwei Besten auf Wunsch eine Wildcard. Klassen ohne Meldung bleiben unberührt und sind auch kein Ziel.
     */
    @Override
    public List<Eroeffnungsvorschlag> klasseneroeffnung(Runde runde, Map<Klassenkennung, Integer> meldungen,
                                                       Klasseneroeffnung regel) {
        List<Eroeffnungsvorschlag> out = new ArrayList<>();
        for (Map.Entry<Klassenkennung, Integer> m : meldungen.entrySet()) {
            Klassenkennung k = m.getKey();
            int n = m.getValue();
            int mindestens = JUGEND.contains(k.altersgruppe()) ? regel.mindestensJugend() : regel.mindestens();
            if (n == 0 || n >= mindestens) continue;
            Klassenkennung ziel = null;
            Eroeffnungsvorschlag.Art art = Eroeffnungsvorschlag.Art.KEIN_ZIEL;
            for (String a : aufruecken(k.altersgruppe()).subList(1, aufruecken(k.altersgruppe()).size())) {
                Klassenkennung x = new Klassenkennung(k.bogenklasse(), a, k.geschlecht());
                if (meldungen.getOrDefault(x, 0) > 0) {
                    ziel = x;
                    art = Eroeffnungsvorschlag.Art.AUFRUECKEN;
                    break;
                }
            }
            if (ziel == null) {
                Geschlecht anders = k.geschlecht() == Geschlecht.WEIBLICH ? Geschlecht.MAENNLICH : Geschlecht.WEIBLICH;
                Klassenkennung x = new Klassenkennung(k.bogenklasse(), k.altersgruppe(), anders);
                if (meldungen.getOrDefault(x, 0) > 0) {
                    ziel = x;
                    art = Eroeffnungsvorschlag.Art.ANDERES_GESCHLECHT;
                }
            }
            boolean wildcard = ziel != null && !einheit(runde, k, true, null).equals(einheit(runde, ziel, true, null));
            out.add(new Eroeffnungsvorschlag(k, n, mindestens, art, ziel, wildcard));
        }
        out.sort(java.util.Comparator.comparing((Eroeffnungsvorschlag v) -> v.klasse().bogenklasse())
                .thenComparing(v -> v.klasse().altersgruppe()).thenComparing(v -> v.klasse().geschlecht()));
        return out;
    }

    /**
     * WKO 1.13: Gleiche Bogenklasse, gleicher Pflock bzw. gleiche Auflage und eine Altersstufe (U12 bis U21, Damen
     * und Herren, Ü50 und Ü65), Frauen und Männer gemeinsam. Im Feld (7.1.3) je Bogenklasse, die U-Klassen schießen
     * bei den Erwachsenen mit. Annahme: Wald, FeWa und 3D wie Feld, U10 in der Altersstufe der Jugend.
     */
    @Override
    public String mannschaftsgruppe(Runde runde, Klassenkennung k, boolean meisterschaft) {
        if (runde.parcours()) return k.bogenklasse();
        String stufe = JUGEND.contains(k.altersgruppe()) ? "JUGEND"
                : UE50.equals(k.altersgruppe()) || UE65.equals(k.altersgruppe()) ? "UE50" : "ALLGEMEIN";
        return k.bogenklasse() + "|" + stufe + "|" + einheit(runde, k, meisterschaft, null);
    }

    /**
     * Schießen mehrere Klassen zusammen, nennt der Name alle: „Recurve Damen und Herren“, „Recurve U18 und U21“
     * (Altersstufen nach WKO 1.13). Im Parcours gibt es eine Wertung je Bogenklasse (WKO 7.1.3, 8.1.3, 9.1.3, 10.1.3).
     */
    @Override
    public String mannschaftsname(Runde runde, Klassenkennung k, String klassenname, java.util.Collection<Klassenkennung> gruppe) {
        if (gruppe.size() < 2) return klassenname;
        String bogen = bogenklasse(k.bogenklasse()).name();
        if (runde.parcours()) return bogen;
        boolean frauen = gruppe.stream().anyMatch(x -> x.geschlecht() == Geschlecht.WEIBLICH);
        boolean maenner = gruppe.stream().anyMatch(x -> x.geschlecht() == Geschlecht.MAENNLICH);
        List<String> namen = new ArrayList<>();
        for (String a : List.of(U10, U12, U15, U18, U21, ALLGEMEIN, UE50, UE65)) {
            if (gruppe.stream().noneMatch(x -> x.altersgruppe().equals(a))) continue;
            if (!ALLGEMEIN.equals(a)) namen.add(altersgruppe(a).kuerzel());
            else {
                if (frauen) namen.add("Damen");
                if (maenner) namen.add("Herren");
            }
        }
        String text = namen.size() == 1 ? namen.getFirst()
                : String.join(", ", namen.subList(0, namen.size() - 1)) + " und " + namen.getLast();
        return bogen + " " + text + (frauen && maenner ? "" : frauen ? " weiblich" : " männlich");
    }

    @Override
    public String mannschaftsgruppeFehler(Runde runde) {
        return "Alle Schützen brauchen dieselbe Bogenklasse, Altersstufe und Auflage bzw. im Feld dieselbe Bogenklasse (WKO 1.13).";
    }

    /** WKO 1.10.4: Die Einspruchsfrist endet 15 Minuten nach dem ersten Aushang, das Ende steht auf der Liste. */
    @Override
    public java.util.Optional<java.time.Duration> einspruchsfrist() {
        return java.util.Optional.of(java.time.Duration.ofMinutes(15));
    }

    /** Die WKO regelt keine Rekorde. */
    @Override
    public Rekordregel rekorde() {
        return Rekordregel.KEINE;
    }

    /**
     * WKO 1.9: Vorgeschaltete Meisterschaften in der Halle ab Oktober, im Feld, Wald und 3D nach der letzten DM des
     * Vorjahres (angenommen ab September). Anders als beim DSB auf jeder Ebene.
     */
    @Override
    public boolean folgendesSportjahrErlaubt(Runde runde, Ebene ebene, LocalDate datum) {
        if (ebene == null) return false;
        if (runde.disziplin() == Disziplin.SCHEIBE_HALLE) return datum.getMonthValue() >= 10;
        if (runde.parcours()) return datum.getMonthValue() >= 9;
        return false;
    }

    /** WKO 1.10.4: 15 Minuten nach dem ersten Aushang. */
    @Override
    public java.time.Duration aushangfrist() {
        return java.time.Duration.ofMinutes(15);
    }

    /** Verweis für die Ausschreibung (11 L3). */
    @Override
    public String regelverweis() {
        return "die Wettkampfordnung des DBSV in der jeweils gültigen Fassung";
    }
}
