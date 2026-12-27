package de.apollon.server.ergebnis;

import de.apollon.domain.zettel.Aushangfrist;
import de.apollon.server.protokoll.Aushang;
import de.apollon.server.protokoll.AushangRepository;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.turnier.Turnier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Wann Stechen, Los und Finale möglich sind (07_Neue_Anforderungen D1 Punkt 7, 04_Offene_Fragen Nr. 39): alle
 * Ergebnisse amtlich (oder beanstandet), die amtliche Liste ausgehängt und die Einspruchsfrist abgelaufen.
 * Die Regel steht in {@link Aushangfrist}, hier werden nur die Daten gesammelt.
 */
@Service
@Transactional(readOnly = true)
public class Freigabe {

    /** Ergebnisse und Aushänge eines Turniers, einmal gelesen für alle Klassen. */
    public final class Lage {
        private final Turnier turnier;
        private final List<Ergebnis> ergebnisse;
        private final List<Aushang> amtlicheAushaenge;

        private Lage(Turnier turnier, List<Ergebnis> ergebnisse, List<Aushang> aushaenge) {
            this.turnier = turnier;
            this.ergebnisse = ergebnisse;
            this.amtlicheAushaenge = aushaenge.stream().filter(Aushang::isAmtlich).toList();
        }

        /** Grund, warum es für diese Teilnehmer noch nicht weitergeht, null wenn alles frei ist. */
        public String sperre(Collection<Teilnehmer> beteiligte) {
            if (beteiligte.isEmpty()) return null;
            Set<Long> ids = beteiligte.stream().map(Teilnehmer::getId).collect(Collectors.toSet());
            Set<Integer> startgruppen = beteiligte.stream().map(Teilnehmer::getDurchgang).collect(Collectors.toSet());
            if (turnier.getErsteRunde() != null) {
                // Die erste Runde zählt mit, also müssen auch ihre Zettel amtlich sein (14 M20)
                Set<Long> schuetzen = beteiligte.stream().map(x -> x.getSchuetze().getId()).collect(Collectors.toSet());
                Turnier erste = turnier.getErsteRunde();
                if (Freigabe.this.ergebnisse.imTurnier(erste.getId()).stream()
                        .anyMatch(e -> schuetzen.contains(e.getTeilnehmer().getSchuetze().getId()) && !e.status().entschieden())) {
                    return "In der ersten Runde („" + erste.getName() + "“) sind noch nicht alle Zettel amtlich. Bitte dort zuerst fertig erfassen.";
                }
            }
            boolean mehrereGruppen = startgruppen.size() > 1;
            String wort = turnier.runde().parcours() ? "Gruppe" : "Scheibe";
            Map<String, String> offen = new TreeMap<>();
            for (Ergebnis e : ergebnisse) {
                Teilnehmer x = e.getTeilnehmer();
                if (!ids.contains(x.getId()) || e.status().entschieden()) continue;
                int scheibe = x.getScheibe() == null ? 0 : x.getScheibe();
                String text = wort + " " + scheibe + (mehrereGruppen ? " (" + x.getDurchgang() + ". Startgruppe)" : "");
                offen.put(String.format("%03d|%04d", x.getDurchgang(), scheibe), text);
            }
            boolean alle = true;
            LocalDateTime spaetester = null;
            for (int sg : startgruppen) {
                LocalDateTime erster = amtlicheAushaenge.stream()
                        .filter(a -> a.getDurchgang() == null || Objects.equals(a.getDurchgang(), sg))
                        .map(Aushang::getZeitpunkt).min(LocalDateTime::compareTo).orElse(null);
                if (erster == null) alle = false;
                else if (spaetester == null || erster.isAfter(spaetester)) spaetester = erster;
            }
            return Aushangfrist.sperre(new ArrayList<>(offen.values()), alle, spaetester, turnier.aushangfrist(),
                    LocalDateTime.now()).orElse(null);
        }
    }

    private final ErgebnisRepository ergebnisse;
    private final AushangRepository aushaenge;

    public Freigabe(ErgebnisRepository ergebnisse, AushangRepository aushaenge) {
        this.ergebnisse = ergebnisse;
        this.aushaenge = aushaenge;
    }

    public Lage lage(Turnier t) {
        return new Lage(t, ergebnisse.imTurnier(t.getId()), aushaenge.findByTurnierIdOrderByZeitpunkt(t.getId()));
    }
}
