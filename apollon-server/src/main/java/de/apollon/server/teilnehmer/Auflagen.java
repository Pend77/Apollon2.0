package de.apollon.server.teilnehmer;

import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.planung.Einheiten;
import de.apollon.domain.planung.Rundenvorgabe;
import de.apollon.domain.planung.Wettkampfvorgabe;
import de.apollon.domain.planung.Wettkampfvorgabe.Auflage;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;

import java.util.List;
import java.util.Optional;

/** Auflage eines Teilnehmers: die gewählte, sonst der Vorschlag der Sportordnung. Regeln im Fachkern (Wettkampfvorgabe). */
public final class Auflagen {

    private Auflagen() {
    }

    /** Wählbare Auflagen, erste ist der Vorschlag. Leer bei Feld und 3D. */
    public static List<Auflage> wahl(Turnier t, Klasse k) {
        if (t.getTyp() != Turniertyp.HALLE && t.getTyp() != Turniertyp.FREILUFT) return List.of();
        return Wettkampfvorgabe.wahl(t.getTyp(), k.getBogenart(), k.getAltersklasse(), t.isMeisterschaft());
    }

    public static List<Auflage> wahl(Teilnehmer x) {
        return wahl(x.getTurnier(), x.getKlasse());
    }

    public static Auflage effektiv(Teilnehmer x) {
        List<Auflage> w = wahl(x);
        if (w.isEmpty()) return null;
        return x.getAuflage() != null && w.contains(x.getAuflage()) ? x.getAuflage() : w.get(0);
    }

    /** Entfernung und die tatsächlich geschossene Auflage. Leer bei Feld und 3D. */
    public static Optional<Wettkampfvorgabe> vorgabe(Teilnehmer x) {
        Turnier t = x.getTurnier();
        Klasse k = x.getKlasse();
        return Einheiten.vorgabe(t.getTyp(), k.getBogenart(), k.getAltersklasse(), t.isMeisterschaft()).map(v -> v.mitAuflage(effektiv(x)));
    }

    /** Wer sich eine Scheibe teilen darf: gleiche Entfernung und gleiche Auflage. */
    public static String einheit(Teilnehmer x) {
        Turnier t = x.getTurnier();
        Klasse k = x.getKlasse();
        return Einheiten.einheit(t.getTyp(), k.getBogenart(), k.getAltersklasse(), t.isMeisterschaft(), effektiv(x));
    }

    /** Pfeile je Distanz und Passe, Zahl der Distanzen und erlaubte Pfeilwerte dieses Teilnehmers (Fachkern). */
    public static Rundenvorgabe rundenvorgabe(Teilnehmer x) {
        Turnier t = x.getTurnier();
        Klasse k = x.getKlasse();
        return Rundenvorgabe.fuer(t.getTyp(), t.getDistanzen(), k.getBogenart(), k.getAltersklasse(), t.isMeisterschaft(), effektiv(x));
    }

    public static String kurz(Teilnehmer x) {
        Auflage a = effektiv(x);
        return a == null ? null : a.kurz();
    }
}
