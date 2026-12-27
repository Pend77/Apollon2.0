package de.apollon.server.teilnehmer;

import de.apollon.domain.planung.Rundenvorgabe;
import de.apollon.domain.planung.Wettkampfvorgabe;
import de.apollon.domain.planung.Wettkampfvorgabe.Auflage;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;

import java.util.List;
import java.util.Optional;

/**
 * Auflage eines Teilnehmers: die gewählte, sonst der Vorschlag des Regelwerks. Die Regeln stehen im Fachkern
 * ({@link de.apollon.domain.regelwerk.Regelwerksdefinition}).
 */
public final class Auflagen {

    private Auflagen() {
    }

    /** Wählbare Auflagen, erste ist der Vorschlag. Leer bei Parcours. */
    public static List<Auflage> wahl(Turnier t, Klasse k) {
        return t.regeln().auflagen(t.runde(), k.kennung(), t.isMeisterschaft());
    }

    public static List<Auflage> wahl(Teilnehmer x) {
        return wahl(x.getTurnier(), x.getKlasse());
    }

    public static Auflage effektiv(Teilnehmer x) {
        List<Auflage> w = wahl(x);
        if (w.isEmpty()) return null;
        return x.getAuflage() != null && w.contains(x.getAuflage()) ? x.getAuflage() : w.get(0);
    }

    /** Entfernung und die tatsächlich geschossene Auflage. Leer bei Parcours. */
    public static Optional<Wettkampfvorgabe> vorgabe(Teilnehmer x) {
        Turnier t = x.getTurnier();
        return t.regeln().vorgabe(t.runde(), x.getKlasse().kennung(), t.isMeisterschaft()).map(v -> v.mitAuflage(effektiv(x)));
    }

    /** Wer sich eine Scheibe teilen darf: gleiche Entfernung und gleiche Auflage, im Parcours gleicher Pflock. */
    public static String einheit(Teilnehmer x) {
        Turnier t = x.getTurnier();
        if (x.getKlasse().pflock() != null) return x.getKlasse().pflock().einheit();
        return t.regeln().einheit(t.runde(), x.getKlasse().kennung(), t.isMeisterschaft(), effektiv(x));
    }

    /** Pfeile je Distanz und Passe, Zahl der Distanzen und erlaubte Pfeilwerte dieses Teilnehmers (Fachkern). */
    public static Rundenvorgabe rundenvorgabe(Teilnehmer x) {
        Turnier t = x.getTurnier();
        return t.regeln().rundenvorgabe(t.runde(), t.getDistanzen(), x.getKlasse().kennung(), t.isMeisterschaft(), effektiv(x));
    }

    public static String kurz(Teilnehmer x) {
        Auflage a = effektiv(x);
        return a == null ? null : a.kurz();
    }
}
