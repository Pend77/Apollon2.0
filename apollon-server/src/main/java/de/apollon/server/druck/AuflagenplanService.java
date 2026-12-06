package de.apollon.server.druck;

import de.apollon.domain.planung.Auflagenplan;
import de.apollon.domain.planung.Auflagenschema;
import de.apollon.domain.planung.Scheibenbelegung.Auflagenbild;
import de.apollon.server.planung.ScheibenplanService;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Auflagenplan für die Helfer (07 K3): je Scheibe das Schema mit den Buchstaben, oben der Bedarf je Auflage und
 * Startgruppe, dazu der Umbau zwischen den Startgruppen. Dieselben Daten zeigt die Druckansicht und setzt das PDF
 * ({@link AuflagenplanPdf}). Die Regeln stehen im Fachkern ({@link Auflagenplan}, {@link Auflagenschema}).
 */
@Service
@Transactional(readOnly = true)
public class AuflagenplanService {

    /** @param auflagen Zeilen wie „links: 2 × 40er (A, C)“, @param umbau was nach dieser Startgruppe zu tun ist */
    public record Scheibe(int nummer, Integer entfernung, List<ScheibenplanService.Figur> figuren, List<String> auflagen,
                          String umbau) {
    }

    public record Startgruppe(int nummer, String titel, LocalDateTime startzeit, List<Scheibe> scheiben,
                              List<String> umbauDanach) {
    }

    /** Zahl je Startgruppe in deren Reihenfolge und der Höchstwert zum Bereitlegen. */
    public record Bedarf(String auflage, String kurz, List<Integer> jeStartgruppe, int hoechstens) {
    }

    /** @param schiessleitung LINKS oder RECHTS, damit die Helfer die Richtung erkennen (09 K6), sonst null */
    public record Daten(String turnier, String untertitel, String scheibenwort, String entfernungEinheit,
                        List<Bedarf> bedarf, List<Startgruppe> startgruppen, String schiessleitung) {
    }

    private final TurnierRepository turniere;
    private final ScheibenplanService plan;

    public AuflagenplanService(TurnierRepository turniere, ScheibenplanService plan) {
        this.turniere = turniere;
        this.plan = plan;
    }

    public Daten daten(long turnierId) {
        Turnier t = turniere.findById(turnierId).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
        if (t.runde().parcours()) {
            throw new IllegalArgumentException("Bei Feld und 3D gibt es keinen Auflagenplan. Die Ziele stehen im Parcours.");
        }
        List<Auflagenplan.Startgruppe> gruppen = plan.belegung(turnierId).stream()
                .filter(g -> !g.scheiben().isEmpty()).toList();
        Map<Integer, Map<Integer, Integer>> entfernungen = plan.entfernungen(turnierId);

        Map<String, String> umbauJeScheibe = new HashMap<>();
        Map<Integer, List<String>> umbauJeGruppe = new HashMap<>();
        for (Auflagenplan.Umbau u : Auflagenplan.umbau(gruppen)) {
            umbauJeScheibe.put(u.nachStartgruppe() + "|" + u.scheibe(), u.was());
            umbauJeGruppe.computeIfAbsent(u.nachStartgruppe(), k -> new ArrayList<>()).add(u.text());
        }

        List<Startgruppe> out = new ArrayList<>();
        for (Auflagenplan.Startgruppe g : gruppen) {
            List<Scheibe> scheiben = new ArrayList<>();
            for (Auflagenplan.Scheibe s : g.scheiben()) {
                scheiben.add(new Scheibe(s.nummer(), entfernungen.getOrDefault(g.nummer(), Map.of()).get(s.nummer()),
                        Auflagenschema.figuren(s.bilder()).stream().map(ScheibenplanService.Figur::aus).toList(),
                        s.bilder().stream().map(AuflagenplanService::zeile).toList(),
                        umbauJeScheibe.get(g.nummer() + "|" + s.nummer())));
            }
            var dg = t.getDurchgangsplan().stream().filter(d -> d.getNummer() == g.nummer()).findFirst();
            out.add(new Startgruppe(g.nummer(), dg.map(de.apollon.server.turnier.Durchgang::getTitel).orElse(null),
                    dg.map(de.apollon.server.turnier.Durchgang::getStartzeit).orElse(null), scheiben,
                    umbauJeGruppe.getOrDefault(g.nummer(), List.of())));
        }
        List<Bedarf> bedarf = Auflagenplan.bedarf(gruppen).stream()
                .map(b -> new Bedarf(b.auflage().bezeichnung(), b.auflage().kurz(), b.jeStartgruppe(), b.hoechstens())).toList();
        String untertitel = (t.getGesamttitel() == null || t.getGesamttitel().isBlank() ? t.getName() : t.getGesamttitel())
                + (t.getOrt() == null || t.getOrt().isBlank() ? "" : ", " + t.getOrt());
        return new Daten(t.getName(), untertitel, ScheibenplanService.wort(t), t.runde().einheit().kurz(), bedarf, out,
                t.schiessleitung().sortiert() ? t.schiessleitung().name() : null);
    }

    /** „links: 2 × 40er (A, C)“, „alle: 1 × 122-cm-Auflage (A, B, C, D)“. */
    static String zeile(Auflagenbild b) {
        String wo = b.haelfte() == null ? "alle" : b.haelfte() == de.apollon.domain.planung.Scheibenbelegung.Haelfte.LINKS ? "links" : "rechts";
        StringBuilder p = new StringBuilder();
        for (char c : b.positionen()) p.append(p.isEmpty() ? "" : ", ").append(c);
        return wo + ": " + b.anzahl() + " × " + b.auflage().kurz() + " (" + p + ")";
    }
}
