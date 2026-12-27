package de.apollon.server.teilnehmer;

import de.apollon.domain.klassen.Klassenaufstieg;
import de.apollon.domain.meldung.Platzverteilung;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.server.protokoll.AenderungService;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * W2 „Alle in die nächsthöhere Klasse setzen“ für Klassen unter der Mindestzahl (04 Nr. 63). Wohin es geht, sagt
 * {@link Klassenaufstieg}. Umgesetzt wird nur, was die Vorschau gezeigt hat und das Büro bestätigt.
 */
@Service
public class KlassenaufstiegService {

    /**
     * Ein Schütze der Klasse.
     *
     * @param zielNummer null, wenn es für ihn keine höhere Klasse gibt
     * @param grund      warum er nicht wechseln kann, null = er wechselt
     */
    public record Wechsel(long teilnehmerId, String name, String verein, Integer zielNummer, String ziel, String grund) {
    }

    /** Meldungen der Zielklasse vorher und nachher. voll ist nur eine Warnung (04 Nr. 64). */
    public record Ziel(int nummer, String klasse, int vorher, int nachher, Integer plaetze, boolean voll) {
    }

    /** @param hinweis warum der Wechsel nicht angeboten wird, sonst null */
    public record Vorschau(int klasseNummer, String klasse, String hinweis, List<Wechsel> wechsel, List<Ziel> ziele) {
    }

    private final TeilnehmerRepository teilnehmer;
    private final TeilnehmerService teilnehmerService;
    private final AenderungService protokoll;

    public KlassenaufstiegService(TeilnehmerRepository teilnehmer, TeilnehmerService teilnehmerService, AenderungService protokoll) {
        this.teilnehmer = teilnehmer;
        this.teilnehmerService = teilnehmerService;
        this.protokoll = protokoll;
    }

    /**
     * Warum W2 für diese Klasse keinen Wechsel anbietet, null = er wird angeboten. Gibt es die Klasseneröffnung des
     * DBSV (WKO 1.11.2), bleibt sie in W3.
     */
    public static String hinweis(Turnier t, Klasse k) {
        if (t.eroeffnung().aktiv()) return "Ob sie eröffnet oder zusammengelegt wird, entscheidet sich in Station 3.";
        if (!Klassenaufstieg.geregelt(t.regeln(), k.kennung())) {
            return "Das Regelwerk nennt für diese Klasse keine höhere.";
        }
        boolean angeboten = Stream.of(Geschlecht.MAENNLICH, Geschlecht.WEIBLICH)
                .filter(g -> k.getGeschlecht() == Geschlecht.GEMISCHT || k.getGeschlecht() == g)
                .anyMatch(g -> Klassenaufstieg.ziel(t.regeln(), k.kennung(), g, kennungen(t)).isPresent());
        return angeboten ? null : "Eine höhere Klasse mit diesem Bogen gibt es in diesem Turnier nicht.";
    }

    @Transactional(readOnly = true)
    public Vorschau vorschau(long turnierId, int klasseNummer) {
        Turnier t = teilnehmerService.turnier(turnierId);
        return vorschau(t, t.klasse(klasseNummer), teilnehmer.alleImTurnier(turnierId));
    }

    private Vorschau vorschau(Turnier t, Klasse von, List<Teilnehmer> alle) {
        String hinweis = hinweis(t, von);
        if (hinweis == null && !Platzverteilung.zuWenige(t.getMindestzahlKlasse(), gemeldet(alle, von))) {
            hinweis = gemeldet(alle, von) == 0 ? "In der Klasse ist niemand gemeldet." : "Die Klasse hat genug Meldungen.";
        }
        if (hinweis != null) return new Vorschau(von.getNummer(), von.getName(), hinweis, List.of(), List.of());
        List<Wechsel> wechsel = new ArrayList<>();
        Map<Klasse, Integer> dazu = new LinkedHashMap<>();
        for (Teilnehmer x : alle) {
            if (x.isAbmeldungEinzel() || !x.getKlasse().getId().equals(von.getId())) continue;
            Klasse nach = Klassenaufstieg.ziel(t.regeln(), von.kennung(), x.getSchuetze().getGeschlecht(), kennungen(t))
                    .flatMap(z -> t.getKlassen().stream().filter(k -> k.kennung().equals(z)).findFirst()).orElse(null);
            String grund = nach == null ? "Eine höhere Klasse mit diesem Bogen gibt es in diesem Turnier nicht."
                    : teilnehmerService.wechselHindernis(t, x, nach);
            if (grund == null) dazu.merge(nach, 1, Integer::sum);
            wechsel.add(new Wechsel(x.getId(), x.anzeigename(), x.vereinsname(), nach == null ? null : nach.getNummer(),
                    nach == null ? null : nach.getName(), grund));
        }
        List<Ziel> ziele = dazu.entrySet().stream().map(e -> {
            Klasse k = e.getKey();
            int vorher = gemeldet(alle, k);
            int nachher = vorher + e.getValue();
            Integer plaetze = t.isPlaetzeJeKlasse() ? k.getPlaetze() : null;
            return new Ziel(k.getNummer(), k.getName(), vorher, nachher, plaetze, plaetze != null && nachher > plaetze);
        }).toList();
        return new Vorschau(von.getNummer(), von.getName(), null, wechsel, ziele);
    }

    /**
     * Setzt die Schützen um. Wird protokolliert.
     *
     * @param bestaetigt was die Vorschau gezeigt hat: Teilnehmer zu Nummer der neuen Klasse. Passt es nicht mehr zum
     *                   Stand, wird nichts geändert.
     */
    @Transactional
    public void bestaetigen(long turnierId, int klasseNummer, Map<Long, Integer> bestaetigt) {
        Turnier t = teilnehmerService.turnier(turnierId);
        List<Teilnehmer> alle = teilnehmer.alleImTurnier(turnierId);
        Vorschau v = vorschau(t, t.klasse(klasseNummer), alle);
        Map<Long, Integer> jetzt = new LinkedHashMap<>();
        v.wechsel().stream().filter(w -> w.grund() == null).forEach(w -> jetzt.put(w.teilnehmerId(), w.zielNummer()));
        if (v.hinweis() != null) throw new IllegalArgumentException(v.hinweis() + " Es wurde niemand umgesetzt.");
        if (jetzt.isEmpty()) throw new IllegalArgumentException("Aus dieser Klasse kann gerade niemand wechseln.");
        if (!jetzt.equals(bestaetigt)) {
            throw new IllegalArgumentException("Die Meldungen haben sich inzwischen geändert. Es wurde niemand umgesetzt. "
                    + "Bitte die Vorschau neu öffnen.");
        }
        var vorher = protokoll.bild(turnierId);
        alle.stream().filter(x -> jetzt.containsKey(x.getId()))
                .forEach(x -> teilnehmerService.klasseWechseln(x, t.klasse(jetzt.get(x.getId()))));
        teilnehmer.flush();
        protokoll.vergleiche(t, vorher);
    }

    private static List<Klassenkennung> kennungen(Turnier t) {
        return t.getKlassen().stream().map(Klasse::kennung).toList();
    }

    private static int gemeldet(List<Teilnehmer> alle, Klasse k) {
        return (int) alle.stream().filter(x -> !x.isAbmeldungEinzel() && x.getKlasse().getId().equals(k.getId())).count();
    }
}
