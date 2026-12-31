package de.apollon.domain.regelwerk.wa;

import de.apollon.domain.finale.Matchformat;
import de.apollon.domain.finale.Wettbewerb;
import de.apollon.domain.mannschaft.Mannschaftsregel;
import de.apollon.domain.model.Ebene;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.model.Wertungsschema;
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

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Regeln von World Archery (07 Aufgabe B4), Book 2 und 3 vom 15.08.2026, Book 4 vom 14.09.2026.
 * Werte und Fundstellen in docs/08_Regelwerke.md Abschnitt 1.
 *
 * <p>Annahmen, wo die Bücher schweigen (auch in docs/fortschritt.md):
 * <ul>
 *   <li>„10er“ im Gleichstand schließt die X ein, wie beim DSB (Book 3, 12.5.1 sagt es nicht ausdrücklich).</li>
 *   <li>Die 1440 Runde gibt es nur als freie Runde ohne Entfernung und Auflage je Klasse, weil Book 2 die
 *       Entfernungen je Klasse nicht nennt.</li>
 *   <li>Feld und 3D kennen nur U18, U21 und die allgemeine Klasse (Book 2, 4.5.2.2 nennt nur diese). Pflöcke für
 *       U15 und 50+, falls ein Veranstalter sie doch anbietet: U15 wie U18, 50+ wie die allgemeine Klasse.</li>
 *   <li>3D mit U18 und U21 wie im Feld, Book 2, 4.5.2.3 nennt nur die Bogenarten.</li>
 *   <li>Mannschafts- und Mixed-Finale auf der Scheibe mit 4, 8 oder 16 Teams wie beim DSB. Im Feld und 3D besteht
 *       eine Mannschaft aus je einem Schützen jeder Bogenart (4.5.2.7).</li>
 *   <li>Teamfinale im Feld und 3D: „die besten acht“ (4.5.2.7). Sind es weniger, schießen die besten 4.</li>
 * </ul>
 */
public final class WaRegelwerk implements Regelwerksdefinition {

    public static final WaRegelwerk INSTANZ = new WaRegelwerk();

    /** Halle 18 m, 60 Pfeile (Book 2, 4.5.1.1). */
    public static final String HALLE_18 = "HALLE_18";
    /** 18 m im Freien, 60 Pfeile (Book 2, 4.5.1.1: 18 m Halle oder Freiluft). */
    public static final String FREI_18 = "FREI_18";
    /** 72 Pfeile im Freien, Entfernung je Kategorie (Book 2, 4.5.1.1). */
    public static final String FREI_72 = "FREI_72";
    /** 1440 Runde (Book 2, 5.3.1.1), nur als freie Runde. */
    public static final String FREI_1440 = "FREI_1440";
    /** Feldrunde, 24 Ziele zu 3 Pfeilen in zwei Einheiten zu 12 (Book 2, 4.5.2.1). */
    public static final String FELD = "FELD";
    /** 3D-Runde, 24 Ziele zu 2 Pfeilen (Book 2, 4.5.2.1). */
    public static final String DREI_D = "DREI_D";

    public static final String RECURVE = "RECURVE";
    public static final String COMPOUND = "COMPOUND";
    public static final String BAREBOW = "BAREBOW";
    public static final String LONGBOW = "LONGBOW";
    public static final String TRADITIONAL = "TRADITIONAL";

    public static final String U15 = "U15";
    public static final String U18 = "U18";
    public static final String U21 = "U21";
    public static final String ALLGEMEIN = "ALLGEMEIN";
    public static final String AB50 = "AB50";

    /** Book 2, 4.5.1.2: Finalfelder 8 bis 104, mit Freilosen. */
    public static final List<Integer> FINALGROESSEN = List.of(8, 16, 24, 32, 64, 104);
    /** Book 2, 4.5.2.5: die besten 24 (Freilose für die besten 8), unter 24 ein Feld für 16. */
    public static final List<Integer> PARCOURS_FINALGROESSEN = List.of(16, 24);

    private static final List<Runde> RUNDEN = List.of(
            new Runde(HALLE_18, "18 m Halle (60 Pfeile)", Disziplin.SCHEIBE_HALLE, Turniertyp.HALLE, 2, 2, 30, 3,
                    Entfernungseinheit.METER, Eingabeart.PFEILWERTE, 1, 4, Turniertyp.HALLE.maxScheibenProDurchgang(),
                    true, null),
            new Runde(FREI_18, "18 m im Freien (60 Pfeile)", Disziplin.SCHEIBE_FREI, Turniertyp.FREILUFT, 2, 2, 30, 3,
                    Entfernungseinheit.METER, Eingabeart.PFEILWERTE, 1, 4, Turniertyp.FREILUFT.maxScheibenProDurchgang(),
                    true, null),
            new Runde(FREI_72, "Im Freien (72 Pfeile)", Disziplin.SCHEIBE_FREI, Turniertyp.FREILUFT, 2, 2, 36, 6,
                    Entfernungseinheit.METER, Eingabeart.PFEILWERTE, 1, 4, Turniertyp.FREILUFT.maxScheibenProDurchgang(),
                    true, null),
            new Runde(FREI_1440, "1440 Runde (144 Pfeile)", Disziplin.SCHEIBE_FREI, Turniertyp.FREILUFT, 4, 4, 36, 6,
                    Entfernungseinheit.METER, Eingabeart.PFEILWERTE, 1, 4, Turniertyp.FREILUFT.maxScheibenProDurchgang(),
                    false, "Entfernungen und Auflagen legt der Veranstalter fest. World Archery nennt sie je Klasse nicht."),
            new Runde(FELD, "Feldrunde (24 Ziele)", Disziplin.FELD, Turniertyp.FELD, 2, 4, 36, 3,
                    Entfernungseinheit.METER, Eingabeart.PFEILWERTE, 1, 4, Turniertyp.FELD.maxScheibenProDurchgang(),
                    true, null),
            new Runde(DREI_D, "3D-Runde (24 Ziele)", Disziplin.DREI_D, Turniertyp.DREI_D, 2, 4, 24, 2,
                    Entfernungseinheit.METER, Eingabeart.PFEILWERTE, 1, 6, Turniertyp.DREI_D.maxScheibenProDurchgang(),
                    true, null));

    private static final Bogenklasse R = new Bogenklasse(RECURVE, "R", "Recurve", null, true);
    private static final Bogenklasse C = new Bogenklasse(COMPOUND, "C", "Compound", null, true);
    private static final Bogenklasse B = new Bogenklasse(BAREBOW, "B", "Barebow", null, false);
    private static final Bogenklasse L = new Bogenklasse(LONGBOW, "L", "Langbogen", null, false);
    private static final Bogenklasse T = new Bogenklasse(TRADITIONAL, "T", "Traditional", null, false);

    /**
     * Book 2, 4.2: Alter nach dem Jahr des Geburtstags. Die allgemeine Klasse steht vorn (Schnittstelle), die
     * Grenzen sind das Alter, das im Jahr des Turniers erreicht wird.
     */
    private static final List<Altersgruppe> ALTERSGRUPPEN = List.of(
            new Altersgruppe(ALLGEMEIN, "", "Herren", "Damen", 21, 49, true, false),
            new Altersgruppe(U21, "U21", "U21 Herren", "U21 Damen", 18, 20, true, false),
            new Altersgruppe(U18, "U18", "U18 Herren", "U18 Damen", 15, 17, true, false),
            new Altersgruppe(U15, "U15", "U15 Herren", "U15 Damen", 0, 14, true, false),
            new Altersgruppe(AB50, "50", "50+ Herren", "50+ Damen", 50, 150, true, false));

    private WaRegelwerk() {
    }

    @Override
    public Regelwerk regelwerk() {
        return Regelwerk.WA;
    }

    @Override
    public List<Runde> runden() {
        return RUNDEN;
    }

    /** Book 2, 4.3: Recurve nicht im 3D, Langbogen und Traditional nur im 3D (im Feld nur Freizeitrunden). */
    @Override
    public List<Bogenklasse> bogenklassen(Runde runde) {
        return switch (runde.disziplin()) {
            case SCHEIBE_HALLE, SCHEIBE_FREI -> List.of(R, C, B);
            case FELD, WALD -> List.of(R, C, B, L, T);
            case DREI_D -> List.of(C, B, L, T);
        };
    }

    @Override
    public List<Bogenklasse> bogenklassen() {
        return List.of(R, C, B, L, T);
    }

    /** Book 2, 4.5.2.2, Fußnote zur Pflocktabelle: Langbogen und Traditional im Feld nur in Freizeitrunden. */
    @Override
    public String hinweis(Runde runde, String bogenklasse) {
        if (runde.disziplin() == Disziplin.FELD && freizeit(bogenklasse)) {
            return bogenklasse(bogenklasse).name() + " schießt im Feld nur in Freizeitrunden (World Archery Book 2, 4.5.2.2).";
        }
        return null;
    }

    private static boolean freizeit(String bogenklasse) {
        return LONGBOW.equals(bogenklasse) || TRADITIONAL.equals(bogenklasse);
    }

    @Override
    public List<Altersgruppe> altersgruppen() {
        return ALTERSGRUPPEN;
    }

    /** Book 2, 4.2: Klasse nach dem Alter, das im Jahr des Turniers erreicht wird. Kein folgendes Sportjahr. */
    @Override
    public Altersgruppe altersgruppe(LocalDate geburt, LocalDate stichtag, boolean folgendesSportjahr) {
        if (geburt == null) return altersgruppe(ALLGEMEIN);
        int alter = alterImJahr(geburt, stichtag);
        if (alter <= 14) return altersgruppe(U15);
        if (alter <= 17) return altersgruppe(U18);
        if (alter <= 20) return altersgruppe(U21);
        if (alter >= 50) return altersgruppe(AB50);
        return altersgruppe(ALLGEMEIN);
    }

    /** Book 2, 4.2: das Alter, das im Kalenderjahr des Turniers erreicht wird. */
    public static int alterImJahr(LocalDate geburt, LocalDate stichtag) {
        return stichtag.getYear() - geburt.getYear();
    }

    /**
     * Book 2, 4.2: Jüngere dürfen in einer älteren Klasse starten, 50+ und alle anderen in der allgemeinen Klasse.
     * Nur eine Klasse je Turnier, das prüft Wizard 2 über die Dublette.
     */
    @Override
    public boolean alterPasst(LocalDate geburt, LocalDate stichtag, boolean folgendesSportjahr, String altersgruppe) {
        if (geburt == null || ALLGEMEIN.equals(altersgruppe)) return true;
        int alter = alterImJahr(geburt, stichtag);
        Altersgruppe a = altersgruppe(altersgruppe);
        return AB50.equals(altersgruppe) ? alter >= a.vonAlter() : alter <= a.bisAlter();
    }

    /**
     * Book 2, 4.4: alle Kategorien der Runde. Langbogen und Traditional ohne Altersklassen, im Feld nur als
     * Freizeitrunde und deshalb nicht im Vorschlag.
     */
    @Override
    public List<Wettkampfklasse> katalog(Runde runde, Ebene ebene) {
        List<Wettkampfklasse> out = new ArrayList<>();
        for (Bogenklasse b : bogenklassen(runde)) {
            if (hinweis(runde, b.schluessel()) != null) continue;
            for (Altersgruppe a : altersgruppen(runde, b.schluessel())) {
                for (Geschlecht g : List.of(Geschlecht.WEIBLICH, Geschlecht.MAENNLICH)) {
                    out.add(klasse(runde, new Klassenkennung(b.schluessel(), a.schluessel(), g)));
                }
            }
        }
        return out;
    }

    /** Altersklassen einer Bogenart in dieser Runde, in der Reihenfolge der Kategorien (Book 2, 4.4). */
    private List<Altersgruppe> altersgruppen(Runde runde, String bogenklasse) {
        if (freizeit(bogenklasse)) return List.of(altersgruppe(ALLGEMEIN));
        if (runde.parcours()) return List.of(altersgruppe(ALLGEMEIN), altersgruppe(U21), altersgruppe(U18));
        return ALTERSGRUPPEN;
    }

    /** Book 2, 4.4: Kürzel aus Bogen, Klasse und Geschlecht, z. B. RU18W, C50M, RW. */
    @Override
    public Wettkampfklasse klasse(Runde runde, Klassenkennung k) {
        Bogenklasse b = bogenklasse(k.bogenklasse());
        Altersgruppe a = altersgruppe(k.altersgruppe());
        String name = b.name() + " " + a.name(k.geschlecht());
        return new Wettkampfklasse(k, name, kuerzel(k));
    }

    /** Book 2, 4.4: Kategoriekürzel. */
    public static String kuerzel(Klassenkennung k) {
        return INSTANZ.bogenklasse(k.bogenklasse()).kuerzel() + INSTANZ.altersgruppe(k.altersgruppe()).kuerzel()
                + (k.geschlecht() == Geschlecht.WEIBLICH ? "W" : "M");
    }

    /**
     * Klasse nach dem Alter. Wird sie nicht angeboten, die nächstältere Klasse derselben Bogenart und desselben
     * Geschlechts (Book 2, 4.2 erlaubt Jüngeren die ältere Klasse), zuletzt die allgemeine Klasse.
     * Langbogen und Traditional haben keine Altersklassen (4.4).
     */
    @Override
    public Klassenvorschlag klassenvorschlag(Runde runde, String bogenklasse, Geschlecht geschlecht, LocalDate geburt,
                                             LocalDate stichtag, boolean folgendesSportjahr, String hoehergemeldet,
                                             Set<Klassenkennung> angeboten) {
        String ak = freizeit(bogenklasse) ? ALLGEMEIN : altersgruppe(geburt, stichtag, false).schluessel();
        Klassenkennung ermittelt = new Klassenkennung(bogenklasse, ak, geschlecht);
        for (String a : aufruecken(ak)) {
            Klassenkennung k = new Klassenkennung(bogenklasse, a, geschlecht);
            if (angeboten.contains(k)) return new Klassenvorschlag(ermittelt, Optional.of(k), !k.equals(ermittelt));
        }
        return new Klassenvorschlag(ermittelt, Optional.empty(), false);
    }

    private static List<String> aufruecken(String ak) {
        return switch (ak) {
            case U15 -> List.of(U15, U18, U21, ALLGEMEIN);
            case U18 -> List.of(U18, U21, ALLGEMEIN);
            case U21 -> List.of(U21, ALLGEMEIN);
            case AB50 -> List.of(AB50, ALLGEMEIN);
            default -> List.of(ALLGEMEIN);
        };
    }

    /** Book 2 4.2: die Klassen, in denen ein Schütze außer seiner eigenen starten darf. */
    @Override
    public List<String> aufstieg(String altersgruppe) {
        return aufruecken(altersgruppe).stream().filter(a -> !a.equals(altersgruppe)).toList();
    }

    /** World Archery kennt keine Höhermeldung. */
    @Override
    public List<String> hoehermeldungen(String eigeneAltersgruppe) {
        return List.of();
    }

    /**
     * Book 2, 4.5.1.1 mit Fußnoten 1 und 2: international die Dreifachauflage in der Halle und die 6-Ring-Auflage für
     * Compound im Freien. Sonst darf der Veranstalter Einfach- oder Dreifach- bzw. 6-Ring-Auflage wählen, auch
     * gemischt. Apollon behandelt eine Meisterschaft wie ein internationales Turnier.
     */
    @Override
    public List<Auflage> auflagen(Runde runde, Klassenkennung k, boolean meisterschaft) {
        return switch (runde.schluessel()) {
            case HALLE_18, FREI_18 -> meisterschaft ? List.of(Auflage.DREIFACH_VERTIKAL)
                    : List.of(Auflage.DREIFACH_VERTIKAL, Auflage.CM40);
            case FREI_72 -> {
                Auflage a = freiluft(k).auflage();
                if (a == Auflage.CM80_6RING && !meisterschaft) yield List.of(Auflage.CM80_6RING, Auflage.CM80);
                yield List.of(a);
            }
            default -> List.of();
        };
    }

    @Override
    public Optional<Wettkampfvorgabe> vorgabe(Runde runde, Klassenkennung k, boolean meisterschaft) {
        return switch (runde.schluessel()) {
            case HALLE_18, FREI_18 -> Optional.of(new Wettkampfvorgabe(18, Auflage.DREIFACH_VERTIKAL, 60, false));
            case FREI_72 -> Optional.of(freiluft(k));
            default -> Optional.empty();
        };
    }

    /**
     * Book 2, 4.5.1.1, 72 Pfeile: Barebow U15 30 m, Recurve U15 40 m, Compound U15 40 m auf 80 cm. Barebow 50 m,
     * Compound 50 m auf 80 cm. Recurve U18 und 50+ 60 m, sonst 70 m. Compound auf 80 cm international als
     * 6-Ring-Auflage (Fußnote 2).
     */
    static Wettkampfvorgabe freiluft(Klassenkennung k) {
        boolean u15 = U15.equals(k.altersgruppe());
        return switch (k.bogenklasse()) {
            case BAREBOW -> new Wettkampfvorgabe(u15 ? 30 : 50, Auflage.CM122, 72, false);
            case COMPOUND -> new Wettkampfvorgabe(u15 ? 40 : 50, Auflage.CM80_6RING, 72, false);
            default -> {
                int m = u15 ? 40 : U18.equals(k.altersgruppe()) || AB50.equals(k.altersgruppe()) ? 60 : 70;
                yield new Wettkampfvorgabe(m, Auflage.CM122, 72, false);
            }
        };
    }

    /**
     * Book 2, 4.5.2.2 (Feld): Gelb Barebow U18 und Langbogen, Blau Recurve U18, Compound U18, Barebow, Barebow U21
     * und Traditional, Rot Recurve und Compound der allgemeinen Klasse und U21.
     * 4.5.2.3 (3D): Compound Rot, Barebow, Langbogen und Traditional Blau.
     */
    @Override
    public Optional<Pflock> pflock(Runde runde, Klassenkennung k) {
        boolean jugend = U18.equals(k.altersgruppe()) || U15.equals(k.altersgruppe());
        return switch (runde.disziplin()) {
            case FELD -> Optional.of(switch (k.bogenklasse()) {
                case LONGBOW -> Pflock.GELB;
                case TRADITIONAL -> Pflock.BLAU;
                case BAREBOW -> jugend ? Pflock.GELB : Pflock.BLAU;
                default -> jugend ? Pflock.BLAU : Pflock.ROT;
            });
            case DREI_D -> Optional.of(COMPOUND.equals(k.bogenklasse()) ? Pflock.ROT : Pflock.BLAU);
            default -> Optional.empty();
        };
    }

    /** Gemeinsam auf eine Scheibe dürfen gleiche Entfernung und Auflage, in den Parcours gleicher Pflock. */
    @Override
    public String einheit(Runde runde, Klassenkennung k, boolean meisterschaft, Auflage gewaehlt) {
        Optional<Pflock> p = pflock(runde, k);
        if (p.isPresent()) return p.get().einheit();
        return vorgabe(runde, k, meisterschaft).map(v -> v.mitAuflage(gewaehlt).einheit())
                .orElse(runde.schluessel() + "|" + (gewaehlt == null ? "frei" : gewaehlt.name()));
    }

    @Override
    public Rundenvorgabe rundenvorgabe(Runde runde, int turnierDistanzen, Klassenkennung k, boolean meisterschaft,
                                       Auflage auflage) {
        Wertungsschema schema = schema(runde);
        Auflage a = null;
        int distanzen = Math.max(1, Math.min(turnierDistanzen, runde.maxDistanzen()));
        Optional<Wettkampfvorgabe> v = vorgabe(runde, k, meisterschaft).map(x -> x.mitAuflage(auflage));
        if (v.isPresent()) {
            a = v.get().auflage();
            distanzen = Math.max(1, Math.min(turnierDistanzen, v.get().pfeileGesamt() / runde.pfeileProDistanz()));
        }
        return new Rundenvorgabe(runde.pfeileProDistanz(), distanzen, runde.pfeileProPasse(), werte(runde, a), schema, a,
                gleichstand(runde), Eingabeart.PFEILWERTE, List.of());
    }

    /**
     * Book 2, 8.1 und 8.2: 122 und 80 cm X und 10 bis 1, 6-Ring-Auflage X und 10 bis 5, 40 cm in der Halle 10 bis 1,
     * Dreifachauflage 10 bis 6 (Compound wertet dort nur die innere 10, das entscheidet der Schreiber am Platz).
     * Auf 18 m gibt es kein X, weil der Gleichstand dort 10er und 9er zählt (Book 3, 12.5.1). Feld 6 bis 1,
     * 3D 11, 10, 8, 5. Zuletzt M.
     */
    static List<String> werte(Runde runde, Auflage a) {
        List<String> w = new ArrayList<>();
        switch (runde.schluessel()) {
            case HALLE_18, FREI_18 -> bis(w, 10, a == Auflage.DREIFACH_VERTIKAL ? 6 : 1);
            case FELD -> bis(w, 6, 1);
            case DREI_D -> w.addAll(List.of("11", "10", "8", "5"));
            default -> {
                w.add("X");
                bis(w, 10, a == Auflage.CM80_6RING ? 5 : 1);
            }
        }
        w.add("M");
        return List.copyOf(w);
    }

    private static void bis(List<String> w, int von, int bis) {
        for (int i = von; i >= bis; i--) w.add(String.valueOf(i));
    }

    /** Zähler und Prüfung wie beim DSB: kurze Entfernung 10er und 9er, lange X und 10er, Feld, 3D. */
    private static Wertungsschema schema(Runde runde) {
        return switch (runde.schluessel()) {
            case HALLE_18, FREI_18 -> Wertungsschema.HALLE;
            case FELD -> Wertungsschema.FELD;
            case DREI_D -> Wertungsschema.DREI_D;
            default -> Wertungsschema.FREILUFT;
        };
    }

    /**
     * Book 3, 12.5.1: lange Entfernung erst X, dann 10er (einschließlich X, Annahme). Kurze Entfernung (18 m) erst
     * 10er, dann 9er. Book 4, 22.3.1: Feld erst 6er, dann 5er, 3D erst 11er, dann 10er. Danach gleichrangig, nur für
     * die Setzliste das Los. Um den Einzug ins Finale wird gleich nach den Ringen gestochen (12.5.2, 22.3.2).
     */
    @Override
    public Gleichstandsregel gleichstand(Runde runde) {
        return Gleichstandsregel.aus(schema(runde));
    }

    /** Vorauswahl der Finalklassen: Recurve und Compound Men und Women. Vorgabe des Anwenders, keine Regel der Sportordnung (11 L2). */
    @Override
    public boolean finalVorauswahl(Klassenkennung k) {
        return ALLGEMEIN.equals(k.altersgruppe()) && (RECURVE.equals(k.bogenklasse()) || COMPOUND.equals(k.bogenklasse()));
    }

    /**
     * Book 2, 4.5.1.2: Scheibe Einzel mit 8 bis 104 Plätzen und Freilosen. 4.5.2.5 und 4.5.2.6: Feld und 3D die
     * besten 24, dann Halbfinale und Medaillen über 4 Ziele. 1440 Runde ohne Finale.
     */
    @Override
    public Optional<Finalregel> finale(Runde runde, Wettbewerb wettbewerb) {
        if (!runde.finaleMoeglich()) return Optional.empty();
        if (runde.parcours()) {
            return wettbewerb == Wettbewerb.EINZEL
                    ? Optional.of(new Finalregel(Finalregel.Art.WA_PARCOURS, PARCOURS_FINALGROESSEN, 24, 2))
                    // 4.5.2.7: die besten acht Teams und Mixed Teams
                    : Optional.of(new Finalregel(Finalregel.Art.SETZLISTE, List.of(4, 8), 8, 4));
        }
        if (wettbewerb == Wettbewerb.EINZEL) {
            return Optional.of(new Finalregel(Finalregel.Art.SETZLISTE, FINALGROESSEN, 104, 2));
        }
        return Optional.of(new Finalregel(Finalregel.Art.SETZLISTE, List.of(4, 8, 16), 16, 4));
    }

    /**
     * Book 3, 12.5.2: Team und Mixed nach Summe, dann bester, dann zweitbester Pfeil (docs/08_Regelwerke.md). Im Feld und
     * 3D nach der Summe gleich der Pfeil näher am Zentrum (Book 4, 22.3.3.2 und 22.3.3.3).
     */
    @Override
    public de.apollon.domain.finale.Stechregel stechregel(Runde runde, Wettbewerb wettbewerb) {
        if (runde.parcours()) return de.apollon.domain.finale.Stechregel.SUMME_NAEHER;
        return wettbewerb == Wettbewerb.MANNSCHAFT || wettbewerb == Wettbewerb.MIXED
                ? de.apollon.domain.finale.Stechregel.SUMME_BESTER_PFEIL
                : de.apollon.domain.finale.Stechregel.SUMME_NAEHER;
    }

    /**
     * Book 2, 4.5.1.2 und Book 3, 12.1.4: Recurve und Barebow im Satzsystem (Einzel 5 Sätze zu 3 Pfeilen, Team 4 zu 6,
     * Mixed 4 zu 4), Compound kumulativ. Feld und 3D Ringe über 6 Ziele, in den Finalrunden 4 Ziele.
     * Teams schießen dort immer 4 Ziele (Book 2, 4.5.2.7), je Ziel 3 Pfeile im Feld und 4 im 3D (Book 4, 20.3.2), Mixed
     * 4 Pfeile (20.3.3).
     */
    @Override
    public Matchformat matchformat(Runde runde, String bogenklasse, Wettbewerb wettbewerb) {
        if (runde.disziplin() == Disziplin.FELD) {
            return switch (wettbewerb) {
                case MANNSCHAFT -> Matchformat.PARCOURS_FELD_TEAM;
                case MIXED -> Matchformat.PARCOURS_FELD_MIXED;
                default -> Matchformat.PARCOURS_FELD;
            };
        }
        if (runde.disziplin() == Disziplin.DREI_D) {
            return wettbewerb == Wettbewerb.MANNSCHAFT || wettbewerb == Wettbewerb.MIXED ? Matchformat.PARCOURS_3D_TEAM : Matchformat.PARCOURS_3D;
        }
        boolean compound = COMPOUND.equals(bogenklasse);
        return switch (wettbewerb) {
            case EINZEL, GESAMT -> compound ? Matchformat.EINZEL_KUMULATIV : Matchformat.EINZEL_SATZ;
            case MANNSCHAFT -> compound ? Matchformat.TEAM_KUMULATIV : Matchformat.TEAM_SATZ;
            case MIXED -> compound ? Matchformat.MIXED_KUMULATIV : Matchformat.MIXED_SATZ;
        };
    }

    /** Book 2, 4.5.1.2: Mannschaft aus 3 Schützen derselben Bogenart und desselben Geschlechts. */
    @Override
    public Mannschaftsregel mannschaft(Runde runde, boolean meisterschaft) {
        return Mannschaftsregel.vonSchluessel(Mannschaftsregel.vorschlag(meisterschaft));
    }

    /**
     * Bogenarten einer Mannschaft im Parcours: Feld Recurve, Compound und Barebow (Book 2, 5.1.2.2), 3D Compound,
     * Barebow, Longbow und Traditional (5.1.4 und Book 4, 20.3.2: vier Pfeile, einer je Mitglied).
     */
    private static List<String> teamboegen(Runde runde) {
        return runde.disziplin() == Disziplin.FELD ? List.of(RECURVE, COMPOUND, BAREBOW) : List.of(COMPOUND, BAREBOW, LONGBOW, TRADITIONAL);
    }

    /** Book 2, 4.5.2.7: je ein Schütze jeder Bogenart, alle zählen für die Setzliste (4.5.2.7.1). */
    @Override
    public Mannschaftsregel mannschaftsregel(Runde runde, Mannschaftsregel gewaehlt) {
        if (!runde.parcours() || !gewaehlt.gleicheKlasse()) return gewaehlt;
        int n = teamboegen(runde).size();
        return new Mannschaftsregel("Nach World Archery (" + n + " Schützen, je einer jeder Bogenart, alle zählen)", n, n, n, true, true);
    }

    /** Im Parcours dasselbe Geschlecht (4.5.2.7) und dieselbe Altersklasse (5.1.2.2), der Bogen ist verschieden. */
    @Override
    public String mannschaftsgruppe(Runde runde, Klassenkennung k, boolean meisterschaft) {
        return runde.parcours() ? k.altersgruppe() + "|" + k.geschlecht() : Regelwerksdefinition.super.mannschaftsgruppe(runde, k, meisterschaft);
    }

    @Override
    public String mannschaftsgruppeFehler(Runde runde) {
        return runde.parcours() ? "Alle Schützen brauchen dasselbe Geschlecht und dieselbe Altersklasse (World Archery Book 2, 4.5.2.7)."
                : "Alle Schützen müssen in derselben Klasse starten (World Archery Book 2, 4.5.1.2).";
    }

    @Override
    public List<String> pruefeMannschaft(Runde runde, List<Klassenkennung> mitglieder) {
        if (!runde.parcours()) return List.of();
        List<String> soll = teamboegen(runde);
        List<String> ist = mitglieder.stream().map(Klassenkennung::bogenklasse).toList();
        if (ist.size() == soll.size() && ist.containsAll(soll)) return List.of();
        return List.of("Die Mannschaft braucht je einen Schützen mit "
                + soll.stream().map(b -> bogenklasse(b).name()).collect(java.util.stream.Collectors.joining(", ")) + ".");
    }

    @Override
    public String mannschaftsname(Runde runde, Klassenkennung k, String klassenname, java.util.Collection<Klassenkennung> gruppe) {
        return runde.parcours() ? altersgruppe(k.altersgruppe()).name(k.geschlecht()) : klassenname;
    }

    @Override
    public int teamgroesse(Runde runde, Wettbewerb wettbewerb) {
        return runde.parcours() && wettbewerb == Wettbewerb.MANNSCHAFT ? teamboegen(runde).size()
                : Regelwerksdefinition.super.teamgroesse(runde, wettbewerb);
    }

    @Override
    public Klasseneroeffnung eroeffnung() {
        return Klasseneroeffnung.KEINE;
    }

    /**
     * Book 2, Art. 5: mindestens 1 Ring mehr. Bei voller Ringzahl ab 30 m mindestens ein X mehr. Gleichstand am
     * selben Tag ergibt gemeinsame Halter. Die Grenze 30 m prüft Phase F.
     */
    @Override
    public Rekordregel rekorde() {
        return new Rekordregel(1, true, true, true);
    }

    /** Rekordklasse der Mannschaften im Feld und 3D, in denen jede Bogenart einmal vertreten ist. */
    public static final String ALLE_BOEGEN = "ALLE";

    @Override
    public List<Bogenklasse> rekordBogenklassen() {
        List<Bogenklasse> alle = new java.util.ArrayList<>(bogenklassen());
        alle.add(new Bogenklasse(ALLE_BOEGEN, "Alle", "Alle Bogenarten", null, false));
        return alle;
    }

    /**
     * Vom Anwender bestätigt (04 Nr. 94): Im Feld und 3D mischt eine Mannschaft die Bogenarten, ihr Rekord zählt in einer eigenen
     * Klasse „Alle Bogenarten“. Welche Verbände solche Rekorde führen, steht im Rekordstamm, ohne Eintrag dort wird
     * nichts markiert.
     */
    @Override
    public java.util.Optional<Klassenkennung> rekordklasseMannschaft(Runde runde, Klassenkennung k) {
        return java.util.Optional.of(runde.parcours() ? new Klassenkennung(ALLE_BOEGEN, k.altersgruppe(), k.geschlecht()) : k);
    }

    /** Book 2, 5.3.1.1: Weltrekorde gibt es für die Runden auf der Scheibe, nicht im Feld und 3D. */
    @Override
    public boolean rekordMoeglich(Runde runde, Ebene turnierEbene, boolean meisterschaft, boolean international,
                                  de.apollon.domain.rekord.Rekordebene rekordebene) {
        return rekordebene != de.apollon.domain.rekord.Rekordebene.WELT || !runde.parcours();
    }

    /** World Archery rechnet nach dem Jahr des Turniers, ein folgendes Sportjahr gibt es nicht. */
    @Override
    public boolean folgendesSportjahrErlaubt(Runde runde, Ebene ebene, LocalDate datum) {
        return false;
    }

    /** Book 2, 3.12.3.1: Absicht zum Einspruch binnen 5 Minuten nach Ende der Runde. */
    @Override
    public java.time.Duration aushangfrist() {
        return java.time.Duration.ofMinutes(5);
    }

    /** Verweis für die Ausschreibung (11 L3). */
    @Override
    public String regelverweis() {
        return "die Regeln von World Archery (Book 2 bis 4) in der jeweils gültigen Fassung";
    }
}
