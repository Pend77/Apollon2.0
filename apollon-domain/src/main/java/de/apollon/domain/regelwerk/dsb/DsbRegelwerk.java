package de.apollon.domain.regelwerk.dsb;

import de.apollon.domain.finale.Finaltabelle;
import de.apollon.domain.finale.Matchformat;
import de.apollon.domain.finale.Teamfinale;
import de.apollon.domain.finale.Wettbewerb;
import de.apollon.domain.klassen.Hoehermeldung;
import de.apollon.domain.klassen.KlassenKatalog;
import de.apollon.domain.klassen.Klassenermittlung;
import de.apollon.domain.klassen.Klassenschluessel;
import de.apollon.domain.klassen.Klassenwahl;
import de.apollon.domain.mannschaft.Mannschaftsregel;
import de.apollon.domain.model.Altersklasse;
import de.apollon.domain.model.Bogenart;
import de.apollon.domain.model.Ebene;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.planung.Einheiten;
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
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Die Sportordnung des DSB (Stand 01.01.2027, docs/05_SpO_Regeln.md). Setzt {@link Regelwerksdefinition} mit den
 * vorhandenen Klassen um ({@link Klassenermittlung}, {@link KlassenKatalog}, {@link Wettkampfvorgabe},
 * {@link Rundenvorgabe}, {@link Finaltabelle}, {@link Teamfinale}, {@link Hoehermeldung}). Die Regeln stehen dort mit
 * ihren Fundstellen. Die Schlüssel sind die Namen der Enums {@link Turniertyp}, {@link Bogenart} und
 * {@link Altersklasse}, damit gespeicherte Werte gleich bleiben.
 */
public final class DsbRegelwerk implements Regelwerksdefinition {

    public static final DsbRegelwerk INSTANZ = new DsbRegelwerk();

    private static final List<Runde> RUNDEN = Arrays.stream(Turniertyp.values()).map(DsbRegelwerk::alsRunde).toList();

    private DsbRegelwerk() {
    }

    private static Runde alsRunde(Turniertyp t) {
        Disziplin d = switch (t) {
            case HALLE -> Disziplin.SCHEIBE_HALLE;
            case FREILUFT -> Disziplin.SCHEIBE_FREI;
            case FELD -> Disziplin.FELD;
            case DREI_D -> Disziplin.DREI_D;
        };
        return new Runde(t.name(), t.bezeichnung(), d, t, t.standardDistanzen(), t.maxDistanzen(), t.pfeileProDistanz(),
                t.pfeileProPasse(), Entfernungseinheit.METER, Eingabeart.PFEILWERTE, 1, t.maxSchuetzenProScheibe(),
                t.maxScheibenProDurchgang(), t.finaleMoeglich(), null);
    }

    /** Die Runde zu einer Turnierart. */
    public static Runde runde(Turniertyp typ) {
        return RUNDEN.get(typ.ordinal());
    }

    public static Turniertyp typ(Runde r) {
        return Turniertyp.valueOf(r.schluessel());
    }

    public static Klassenkennung kennung(Klassenschluessel k) {
        return new Klassenkennung(k.bogen().name(), k.altersklasse().name(), k.geschlecht());
    }

    public static Klassenschluessel schluessel(Klassenkennung k) {
        return new Klassenschluessel(Bogenart.valueOf(k.bogenklasse()), Altersklasse.valueOf(k.altersgruppe()), k.geschlecht());
    }

    @Override
    public Regelwerk regelwerk() {
        return Regelwerk.DSB;
    }

    @Override
    public List<Runde> runden() {
        return RUNDEN;
    }

    @Override
    public List<Bogenklasse> bogenklassen(Runde runde) {
        Turniertyp typ = typ(runde);
        return Arrays.stream(Bogenart.values()).filter(b -> b.angeboten(typ)).map(DsbRegelwerk::bogenklasse).toList();
    }

    @Override
    public List<Bogenklasse> bogenklassen() {
        return Arrays.stream(Bogenart.values()).map(DsbRegelwerk::bogenklasse).toList();
    }

    private static Bogenklasse bogenklasse(Bogenart b) {
        boolean visier = b == Bogenart.RECURVE || b == Bogenart.COMPOUND;
        return new Bogenklasse(b.name(), b.bezeichnung().substring(0, 1), b.bezeichnung(), null, visier);
    }

    @Override
    public List<Altersgruppe> altersgruppen() {
        return Arrays.stream(Altersklasse.values()).map(DsbRegelwerk::altersgruppe).toList();
    }

    private static Altersgruppe altersgruppe(Altersklasse a) {
        return new Altersgruppe(a.name(), String.valueOf(a.nummer(Geschlecht.MAENNLICH)), a.bezeichnung(Geschlecht.MAENNLICH),
                a.bezeichnung(Geschlecht.WEIBLICH), a.vonAlter(), a.bisAlter(), a.national(), a.standardGemischt());
    }

    /** SpO 0.1.5 und 0.7.1: Alter im Sportjahr. Ohne Geburtsdatum Herren bzw. Damen. */
    @Override
    public Altersgruppe altersgruppe(LocalDate geburt, LocalDate stichtag, boolean folgendesSportjahr) {
        if (geburt == null) return altersgruppe(Altersklasse.HERREN);
        int alter = Klassenermittlung.alterImSportjahr(geburt, Klassenermittlung.sportjahr(stichtag, folgendesSportjahr));
        return altersgruppe(Klassenermittlung.altersklasse(alter));
    }

    /** Handbuch 18.1: Ältere dürfen in Herren bzw. Damen starten, Jüngere in einer älteren Klasse. */
    @Override
    public boolean alterPasst(LocalDate geburt, LocalDate stichtag, boolean folgendesSportjahr, String altersgruppe) {
        if (geburt == null) return true;
        Altersklasse ak = Altersklasse.valueOf(altersgruppe);
        int alter = Klassenermittlung.alterImSportjahr(geburt, Klassenermittlung.sportjahr(stichtag, folgendesSportjahr));
        return Klassenermittlung.alterPasstZuKlasse(alter, ak) || alter < ak.vonAlter();
    }

    /** Bei Meisterschaften ohne Schüler C (SpO 6.1.2). */
    @Override
    public List<Wettkampfklasse> katalog(Runde runde, Ebene ebene) {
        return KlassenKatalog.standard(typ(runde), ebene != null).stream()
                .map(k -> klasse(runde, kennung(k))).toList();
    }

    @Override
    public Wettkampfklasse klasse(Runde runde, Klassenkennung k) {
        Klassenschluessel s = schluessel(k);
        return new Wettkampfklasse(k, s.bezeichnung(), s.spoZiffer(typ(runde)).orElse(null));
    }

    /** SpO 0.7.1 und 0.7.1.1: Klasse nach Alter, Höhermeldung geht vor, sonst nächsthöhere angebotene Klasse. */
    @Override
    public Klassenvorschlag klassenvorschlag(Runde runde, String bogenklasse, Geschlecht geschlecht, LocalDate geburt,
                                             LocalDate stichtag, boolean folgendesSportjahr, String hoehergemeldet,
                                             Set<Klassenkennung> angeboten) {
        Klassenschluessel ermittelt = Klassenermittlung.standard().ermittle(Bogenart.valueOf(bogenklasse), geschlecht, geburt,
                Klassenermittlung.sportjahr(stichtag, folgendesSportjahr),
                hoehergemeldet == null ? null : Altersklasse.valueOf(hoehergemeldet));
        Set<Klassenschluessel> da = angeboten.stream().map(DsbRegelwerk::schluessel).collect(Collectors.toSet());
        Klassenwahl.Vorschlag v = Klassenwahl.vorschlag(ermittelt, geschlecht, da);
        return new Klassenvorschlag(kennung(ermittelt), v.klasse().map(DsbRegelwerk::kennung), v.ausgewichen());
    }

    /** SpO 0.7.1.1: nächsthöhere Klasse, sonst Herren bzw. Damen. */
    @Override
    public List<String> naechsthoehere(String altersgruppe) {
        return Klassenwahl.ausweichen(Altersklasse.valueOf(altersgruppe)).stream().map(Enum::name).toList();
    }

    @Override
    public List<String> hoehermeldungen(String eigeneAltersgruppe) {
        Altersklasse eigene = Altersklasse.valueOf(eigeneAltersgruppe);
        return Arrays.stream(Altersklasse.values()).filter(a -> Hoehermeldung.istHoeher(eigene, a)).map(Enum::name).toList();
    }

    @Override
    public List<Auflage> auflagen(Runde runde, Klassenkennung k, boolean meisterschaft) {
        Turniertyp typ = typ(runde);
        if (typ != Turniertyp.HALLE && typ != Turniertyp.FREILUFT) return List.of();
        Klassenschluessel s = schluessel(k);
        return Wettkampfvorgabe.wahl(typ, s.bogen(), s.altersklasse(), meisterschaft);
    }

    @Override
    public Optional<Wettkampfvorgabe> vorgabe(Runde runde, Klassenkennung k, boolean meisterschaft) {
        Klassenschluessel s = schluessel(k);
        return Einheiten.vorgabe(typ(runde), s.bogen(), s.altersklasse(), meisterschaft);
    }

    /**
     * Feld, SpO 6.6.1.1 (Teil 6 Seite 39): Gelb Schüler A Recurve und Jugend Blank, Blau Jugend Recurve und Compound
     * sowie alle anderen Blank, Rot alle anderen Recurve und Compound. 3D, SpO 6.7.1.1 und 6.7.1.2 (Teil 6 Seite 48),
     * alle Klassen: Blau Blankbogen, Langbogen und Traditioneller Bogen, Rot Recurve und Compound.
     * <p>
     * Schüler A Blank und Compound sowie Schüler B und C nennt die Tabelle nicht. Sie bekommen keinen Pflock, das Büro
     * legt ihn fest (04 Nr. 68). Dasselbe gilt für Langbogen und Traditionellen Bogen im Feld.
     */
    @Override
    public Optional<Pflock> pflock(Runde runde, Klassenkennung k) {
        Klassenschluessel s = schluessel(k);
        boolean mitVisier = s.bogen() == Bogenart.RECURVE || s.bogen() == Bogenart.COMPOUND;
        return switch (typ(runde)) {
            case DREI_D -> Optional.of(mitVisier ? Pflock.ROT : Pflock.BLAU);
            case FELD -> {
                if (!mitVisier && s.bogen() != Bogenart.BLANKBOGEN) yield Optional.empty();
                yield switch (s.altersklasse()) {
                    case SCHUELER_A -> s.bogen() == Bogenart.RECURVE ? Optional.of(Pflock.GELB) : Optional.empty();
                    case SCHUELER_B, SCHUELER_C -> Optional.empty();
                    case JUGEND -> Optional.of(mitVisier ? Pflock.BLAU : Pflock.GELB);
                    default -> Optional.of(mitVisier ? Pflock.ROT : Pflock.BLAU);
                };
            }
            default -> Optional.empty();
        };
    }

    @Override
    public List<Pflock> pflockWahl(Runde runde) {
        return typ(runde) == Turniertyp.FELD ? List.of(Pflock.GELB, Pflock.BLAU, Pflock.ROT) : List.of();
    }

    /** Halle und im Freien gleiche Entfernung und Auflage, im Parcours gleicher Pflock (04 Nr. 10). */
    @Override
    public String einheit(Runde runde, Klassenkennung k, boolean meisterschaft, Auflage gewaehlt) {
        Klassenschluessel s = schluessel(k);
        Optional<Pflock> p = pflock(runde, k);
        if (p.isPresent()) return p.get().einheit();
        return Einheiten.einheit(typ(runde), s.bogen(), s.altersklasse(), meisterschaft, gewaehlt);
    }

    @Override
    public Rundenvorgabe rundenvorgabe(Runde runde, int turnierDistanzen, Klassenkennung k, boolean meisterschaft,
                                       Auflage auflage) {
        Klassenschluessel s = schluessel(k);
        return Rundenvorgabe.fuer(typ(runde), turnierDistanzen, s.bogen(), s.altersklasse(), meisterschaft, auflage);
    }

    /** SpO 6.4.3.1.1, 6.5.3.1.1, 6.6.7.6, 6.7.8.6, siehe {@link de.apollon.domain.model.Wertungsschema}. */
    @Override
    public Gleichstandsregel gleichstand(Runde runde) {
        return Gleichstandsregel.aus(typ(runde).schema());
    }

    /** Vorauswahl der Finalklassen: Recurve und Compound Herren und Damen. Vorgabe des Anwenders, keine Regel der Sportordnung (11 L2). */
    @Override
    public boolean finalVorauswahl(Klassenkennung k) {
        return Altersklasse.HERREN.name().equals(k.altersgruppe())
                && (Bogenart.RECURVE.name().equals(k.bogenklasse()) || Bogenart.COMPOUND.name().equals(k.bogenklasse()));
    }

    /** SpO 6.4.3.1: Halle 3 Pfeile in 2 Minuten. SpO 6.5.3.1: im Freien 6 Pfeile in 4 Minuten. */
    @Override
    public Optional<de.apollon.domain.regelwerk.Schiesszeit> schiesszeit(Runde runde) {
        return switch (typ(runde)) {
            case HALLE -> Optional.of(new de.apollon.domain.regelwerk.Schiesszeit(3, java.time.Duration.ofMinutes(2), "SpO 6.4.3.1"));
            case FREILUFT -> Optional.of(new de.apollon.domain.regelwerk.Schiesszeit(6, java.time.Duration.ofMinutes(4), "SpO 6.5.3.1"));
            default -> Optional.empty();
        };
    }

    /** SpO 0.13: 50 Euro, soweit die Ausschreibung nichts anderes regelt. */
    @Override
    public Optional<java.math.BigDecimal> einspruchsgebuehr() {
        return Optional.of(java.math.BigDecimal.valueOf(50));
    }

    /** SpO 0.7.6.1 Nr. 9. */
    @Override
    public String regelverweis() {
        return "die Sportordnung des Deutschen Schützenbundes in der jeweils gültigen Fassung";
    }

    /** Einzel nur Halle und im Freien (SpO 6.4.3.2, 6.5.3.2). Mannschaft und Mixed nur im Freien (6.5.3.3). */
    @Override
    public Optional<Finalregel> finale(Runde runde, Wettbewerb wettbewerb) {
        Turniertyp typ = typ(runde);
        if (wettbewerb == Wettbewerb.EINZEL) {
            return typ.finaleMoeglich()
                    ? Optional.of(new Finalregel(Finalregel.Art.SETZLISTE, Finaltabelle.GROESSEN, Finaltabelle.GROESSE_VORSCHLAG, 2))
                    : Optional.empty();
        }
        return Teamfinale.moeglich(typ)
                ? Optional.of(new Finalregel(Finalregel.Art.SETZLISTE, List.of(4, 8, 16), Teamfinale.HOECHSTENS, 4))
                : Optional.empty();
    }

    @Override
    public Matchformat matchformat(Runde runde, String bogenklasse, Wettbewerb wettbewerb) {
        return Teamfinale.format(Bogenart.valueOf(bogenklasse), wettbewerb);
    }

    /** SpO 0.7.2.2 bei Meisterschaften, sonst die freie Regel. */
    @Override
    public Mannschaftsregel mannschaft(Runde runde, boolean meisterschaft) {
        return Mannschaftsregel.vonSchluessel(Mannschaftsregel.vorschlag(meisterschaft));
    }

    @Override
    public Klasseneroeffnung eroeffnung() {
        return Klasseneroeffnung.KEINE;
    }

    /**
     * SpO 0.14 regelt nur Deutsche Rekorde. Ein Ring mehr, Gleichstand zählt nicht. Bei Kreis-, Bezirks- und
     * Landesrekorden legt das Turnier fest, ob Gleichstand zählt (04_Offene_Fragen Nr. 28).
     */
    @Override
    public Rekordregel rekorde() {
        return new Rekordregel(1, false, false, true);
    }

    /**
     * SpO 0.14: Deutsche Rekorde nur bei der DM, bei internationalen Wettkämpfen des DSB und höher. Weltrekorde nur
     * bei internationalen Turnieren (Annahme, die SpO regelt sie nicht). Die übrigen Ebenen regeln die Landesverbände,
     * sie zählen überall, wo W1 sie gewählt hat.
     */
    @Override
    public boolean rekordMoeglich(Runde runde, Ebene turnierEbene, boolean meisterschaft, boolean international,
                                  de.apollon.domain.rekord.Rekordebene rekordebene) {
        return switch (rekordebene) {
            case DEUTSCH -> international || (meisterschaft && turnierEbene == Ebene.DEUTSCH);
            case WELT -> international;
            default -> true;
        };
    }

    /** SpO 0.14: Junioren dürfen Rekorde der Herren- bzw. Damenklasse aufstellen. */
    @Override
    public List<Klassenkennung> rekordAuchIn(Klassenkennung klasse) {
        if (Altersklasse.JUNIOREN.name().equals(klasse.altersgruppe())) {
            return List.of(new Klassenkennung(klasse.bogenklasse(), Altersklasse.HERREN.name(), klasse.geschlecht()));
        }
        return List.of();
    }

    /** SpO 0.1.5, siehe {@link Klassenermittlung#folgendesSportjahrErlaubt}. */
    @Override
    public boolean folgendesSportjahrErlaubt(Runde runde, Ebene ebene, LocalDate datum) {
        return Klassenermittlung.folgendesSportjahrErlaubt(ebene, datum);
    }

    /** SpO 6.3.6.1.7 und 6.1.4: Einspruch bis 20 Minuten nach Veröffentlichung der Ergebnisliste. */
    @Override
    public java.time.Duration aushangfrist() {
        return java.time.Duration.ofMinutes(20);
    }

    /**
     * Halle und Freiluft: Ein Additionsfehler wird berichtigt, es gilt das rechnerisch richtige Ergebnis
     * (SpO 6.3.6.7.2 und 6.3.6.1.6). Feld und 3D: das niedrigste Gesamtergebnis (6.6.7.5 und 6.7.8.5).
     */
    @Override
    public de.apollon.domain.zettel.Zettelregel zettelregel(Runde runde) {
        return runde.parcours() ? de.apollon.domain.zettel.Zettelregel.NIEDRIGERE_SUMME
                : de.apollon.domain.zettel.Zettelregel.PFEILSUMME;
    }
}
