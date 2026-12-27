package de.apollon.server.teilnehmer;

import de.apollon.domain.meldung.Limitrechner;
import de.apollon.server.ergebnis.ErgebnisRepository;
import de.apollon.server.protokoll.AenderungService;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Limitrechner der höheren Meisterschaft in W3 Schritt 1 (04_Offene_Fragen Nr. 42, 45, 46). Die Rechnung steht im
 * Fachkern ({@link Limitrechner}). Hier werden die Meldungen gezählt, Scheiben und Plätze gemerkt und nach Bestätigung
 * durch das Büro die Schützen unter dem Limit abgemeldet.
 * <p>
 * Als Meldung zählt jeder Teilnehmer der Klasse, der nicht abgemeldet ist oder nur wegen des Limits abgemeldet wurde.
 * Meldungen ohne Vorleistung starten immer und nehmen einen Platz (Annahme, etwa Freistart oder Titelverteidiger).
 */
@Service
public class LimitService {

    /** Vorschlag für W3, wenn keine Zahl eingegeben ist. */
    public static final int JE_SCHEIBE_VORSCHLAG = 4;

    /**
     * @param scheiben          Scheiben der Klasse (eingegeben oder vorgeschlagen)
     * @param scheibenVorschlag true, wenn {@code scheiben} der Vorschlag nach Anteil ist
     * @param plaetzeAusStation1 true, wenn {@code plaetze} die in W1 verteilten Plätze der Klasse sind
     * @param anteil            Anteil an allen Meldungen in Prozent, gerundet
     * @param bestaetigt        bestätigtes Limit, null ohne Bestätigung oder wenn alle starten
     * @param abgemeldet        wegen des Limits abgemeldet
     */
    public record KlassenLimit(int nummer, String klasse, int meldungen, int ohneVorleistung, int anteil, int scheiben,
                               boolean scheibenVorschlag, int plaetze, boolean plaetzeAusStation1, Integer ringe, int zugelassen, boolean grenzfall,
                               Integer ringeHoeher, int zugelassenHoeher, Integer bestaetigt, int abgemeldet, String text) {
    }

    /**
     * @param aktiv      nur bei Meisterschaften
     * @param scheiben   Scheiben für alle Meldungen, null solange nicht eingegeben
     * @param verteilt   Summe der Scheiben aller Klassen, kann bei eigenen Zahlen von {@code scheiben} abweichen
     * @param verteiltPlaetze Summe der Plätze aller Klassen
     * @param nachStation1 true, wenn die in W1 verteilten Plätze je Klasse der Vorschlag sind
     * @param ausStation1 true, wenn Scheiben und Schützen je Scheibe aus W1 stammen und noch nicht eingegeben sind
     *                    (11 L1 Punkt 6). Die Scheiben sind dann die Summe über alle Startgruppen.
     */
    public record Uebersicht(boolean aktiv, Integer scheiben, int jeScheibe, int verteilt, int ohneVorleistung,
                             List<KlassenLimit> klassen, boolean ausStation1, int verteiltPlaetze, boolean nachStation1) {
    }

    /**
     * Scheiben für alle Meldungen: eingegeben im Limitrechner, sonst aus W1 als Summe über alle Startgruppen
     * (11 L1 Punkt 6). Ohne Startgruppen gerechnet fehlte bei zwei Startgruppen die Hälfte der Plätze.
     */
    static Integer scheibenGesamt(Turnier t) {
        if (t.getLimitScheiben() != null) return t.getLimitScheiben();
        if (t.getScheiben() == null) return null;
        return t.getScheiben() * t.getDurchgaenge();
    }

    /**
     * Ob die Verteilung aus W1 der Vorschlag ist: nur, solange Scheiben und Schützen je Scheibe dieselben sind wie dort.
     * Wer hier andere Gesamtzahlen eingibt, plant neu, dann gilt wieder der Anteil der Meldungen.
     */
    private static boolean nachStation1(Turnier t, Integer gesamt, int jeScheibe) {
        return t.isPlaetzeJeKlasse() && t.getScheiben() != null && gesamt != null
                && gesamt == t.getScheiben() * t.getDurchgaenge()
                && (t.getSchuetzenJeScheibe() == null || jeScheibe == t.getSchuetzenJeScheibe())
                && t.getKlassen().stream().anyMatch(k -> k.getPlaetze() != null);
    }

    private final TurnierRepository turniere;
    private final TeilnehmerRepository teilnehmer;
    private final ErgebnisRepository ergebnisse;
    private final AenderungService protokoll;

    public LimitService(TurnierRepository turniere, TeilnehmerRepository teilnehmer, ErgebnisRepository ergebnisse,
                        AenderungService protokoll) {
        this.turniere = turniere;
        this.teilnehmer = teilnehmer;
        this.ergebnisse = ergebnisse;
        this.protokoll = protokoll;
    }

    @Transactional(readOnly = true)
    public Uebersicht uebersicht(long turnierId) {
        Turnier t = turnier(turnierId);
        boolean ausStation1 = t.getLimitScheiben() == null && t.getScheiben() != null;
        int jeScheibe = t.getLimitJeScheibe() != null ? t.getLimitJeScheibe()
                : t.getSchuetzenJeScheibe() != null ? t.getSchuetzenJeScheibe() : JE_SCHEIBE_VORSCHLAG;
        Integer gesamt = scheibenGesamt(t);
        if (!t.isMeisterschaft()) return new Uebersicht(false, null, jeScheibe, 0, 0, List.of(), false, 0, false);
        boolean nachStation1 = nachStation1(t, gesamt, jeScheibe);

        Map<Integer, List<Teilnehmer>> jeKlasse = new LinkedHashMap<>();
        t.getKlassen().forEach(k -> jeKlasse.put(k.getNummer(), new ArrayList<>()));
        for (Teilnehmer x : teilnehmer.alleImTurnier(turnierId)) {
            if (x.isAbmeldungEinzel() && !x.isUnterLimit()) continue;
            jeKlasse.computeIfAbsent(x.getKlasse().getNummer(), n -> new ArrayList<>()).add(x);
        }
        Map<Integer, Integer> meldungen = new LinkedHashMap<>();
        jeKlasse.forEach((n, l) -> meldungen.put(n, l.size()));
        int alle = meldungen.values().stream().mapToInt(Integer::intValue).sum();
        Map<Integer, Integer> vorschlag = gesamt == null ? Map.of()
                : Limitrechner.scheibenVorschlag(meldungen, gesamt);

        List<KlassenLimit> klassen = new ArrayList<>();
        int verteilt = 0;
        int verteiltPlaetze = 0;
        int ohneGesamt = 0;
        for (Klasse k : t.getKlassen()) {
            List<Teilnehmer> l = jeKlasse.get(k.getNummer());
            List<Integer> vorleistungen = l.stream().map(Teilnehmer::getVorleistung).filter(v -> v != null).toList();
            int ohne = l.size() - vorleistungen.size();
            ohneGesamt += ohne;
            int anteil = alle == 0 ? 0 : Math.round(100f * l.size() / alle);
            int abgemeldet = (int) l.stream().filter(Teilnehmer::isUnterLimit).count();
            if (gesamt == null) {
                klassen.add(new KlassenLimit(k.getNummer(), k.getName(), l.size(), ohne, anteil, 0, true, 0, false, null,
                        l.size(), false, null, 0, k.getZulassungRinge(), abgemeldet,
                        "Wie viele Scheiben gibt es für alle Meldungen?"));
                continue;
            }
            Limitrechner.Klassenplaetze p = Limitrechner.klassenplaetze(k.getLimitScheiben(),
                    nachStation1 ? k.getPlaetze() : null, vorschlag.getOrDefault(k.getNummer(), 0), jeScheibe);
            verteilt += p.scheiben();
            verteiltPlaetze += p.plaetze();
            int plaetze = p.plaetze();
            Limitrechner.Vorschlag v = Limitrechner.limit(vorleistungen, Math.max(0, plaetze - ohne));
            klassen.add(new KlassenLimit(k.getNummer(), k.getName(), l.size(), ohne, anteil, p.scheiben(),
                    p.quelle() != Limitrechner.Quelle.EIGENE, plaetze, p.quelle() == Limitrechner.Quelle.STATION1, v.ringe(), v.zugelassen() + ohne, v.grenzfall(), v.ringeHoeher(),
                    v.grenzfall() ? v.zugelassenHoeher() + ohne : 0, k.getZulassungRinge(), abgemeldet, text(v, plaetze, ohne)));
        }
        return new Uebersicht(true, gesamt, jeScheibe, verteilt, ohneGesamt, klassen, ausStation1, verteiltPlaetze, nachStation1);
    }

    private static String text(Limitrechner.Vorschlag v, int plaetze, int ohne) {
        String hinweis = ohne == 0 ? "" : " " + ohne + (ohne == 1 ? " Meldung ohne Vorleistung startet" : " Meldungen ohne Vorleistung starten") + " immer.";
        if (v.ringe() == null) return "Alle Meldungen bekommen einen Platz." + hinweis;
        if (!v.grenzfall()) return "Ab " + v.ringe() + " Ringen starten " + (v.zugelassen() + ohne) + " Schützen." + hinweis;
        return "Mehrere haben genau " + v.ringe() + " Ringe. Ab " + v.ringe() + " Ringen starten " + (v.zugelassen() + ohne)
                + " Schützen, dafür fehlen Plätze für " + (v.zugelassen() + ohne - plaetze) + ". Ab " + v.ringeHoeher()
                + " Ringen starten " + (v.zugelassenHoeher() + ohne) + ". Gibt es eine Scheibe mehr oder gilt das höhere Limit?"
                + hinweis;
    }

    /**
     * Scheiben und Schützen je Scheibe. Eigene Zahlen je Klasse überschreiben den Vorschlag, null nimmt den Vorschlag.
     *
     * @param klassen Klassennummer zu Scheiben, fehlende Klassen bleiben, wie sie sind
     */
    @Transactional
    public Uebersicht planung(long turnierId, Integer scheiben, Integer jeScheibe, Map<Integer, Integer> klassen,
                              boolean klassenZuruecksetzen) {
        Turnier t = turnier(turnierId);
        pruefeMeisterschaft(t);
        t.setLimitPlanung(scheiben, jeScheibe);
        for (Klasse k : t.getKlassen()) {
            if (klassenZuruecksetzen) k.setLimitScheiben(null);
            if (klassen != null && klassen.containsKey(k.getNummer())) k.setLimitScheiben(klassen.get(k.getNummer()));
        }
        return uebersicht(turnierId);
    }

    /**
     * Das Büro bestätigt das Limit einer Klasse. Schützen mit Vorleistung darunter werden abgemeldet und verlieren
     * ihren Startplatz. Wer nur wegen eines früheren, höheren Limits abgemeldet war, wird wieder angemeldet.
     *
     * @param ringe Limit, null = alle starten
     */
    @Transactional
    public Uebersicht bestaetigen(long turnierId, int klasseNummer, Integer ringe) {
        Turnier t = turnier(turnierId);
        pruefeMeisterschaft(t);
        if (ringe != null && ringe < 0) throw new IllegalArgumentException("Das Limit darf nicht negativ sein.");
        if (ergebnisse.anzahlImTurnier(turnierId) > 0) {
            throw new IllegalArgumentException("Es gibt schon Ergebnisse. Das Limit lässt sich nicht mehr ändern.");
        }
        Klasse k = t.getKlassen().stream().filter(x -> x.getNummer() == klasseNummer).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Diese Klasse gibt es nicht."));
        var vorher = protokoll.bild(turnierId);
        k.setZulassungRinge(ringe);
        teilnehmer.alleImTurnier(turnierId).stream()
                .filter(x -> x.getKlasse().getId().equals(k.getId()))
                .forEach(x -> x.limitAnwenden(ringe));
        teilnehmer.flush();
        protokoll.vergleiche(t, vorher);
        return uebersicht(turnierId);
    }

    private static void pruefeMeisterschaft(Turnier t) {
        if (!t.isMeisterschaft()) throw new IllegalArgumentException("Den Limitrechner gibt es nur bei Meisterschaften.");
    }

    private Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }
}
