package de.apollon.server.teilnehmer;

import de.apollon.domain.model.Geschlecht;
import de.apollon.server.stamm.Schuetze;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Teilnehmer des Vorjahres als Vorschlag in W2 (07 Aufgabe G1 Punkt 4): „Diese 34 Schützen waren letztes Jahr dabei.
 * Wer ist wieder gemeldet?“ Die Personen kommen aus dem Schützenstamm, die Klasse ermittelt W2 neu.
 */
@Service
public class VorjahrService {

    /**
     * Ein Start im Vorjahr. Wer mit zwei Bögen dabei war, steht zweimal da.
     *
     * @param gemeldet steht mit diesem Bogen schon im neuen Turnier
     */
    public record Schuetzenstart(long schuetzeId, String name, String verein, String bogen, String bogenName,
                                 Geschlecht geschlecht, LocalDate geburtsdatum, boolean gemeldet) {
    }

    /** @param vorjahr „Kreismeisterschaft Halle 2026, 17.01.2026“, null ohne Vorjahr */
    public record Vorschlag(Long vorjahrId, String vorjahr, List<Schuetzenstart> schuetzen) {
    }

    public record Wahl(long schuetzeId, String bogen) {
    }

    /** @param fehler warum nicht gemeldet, sonst null */
    public record Ergebnis(String name, String klasse, String fehler) {
    }

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final TurnierRepository turniere;
    private final TeilnehmerRepository teilnehmer;
    private final TeilnehmerService service;

    private final org.springframework.transaction.support.TransactionTemplate einzeln;

    public VorjahrService(TurnierRepository turniere, TeilnehmerRepository teilnehmer, TeilnehmerService service,
                          org.springframework.transaction.PlatformTransactionManager tm) {
        this.einzeln = new org.springframework.transaction.support.TransactionTemplate(tm);
        this.turniere = turniere;
        this.teilnehmer = teilnehmer;
        this.service = service;
    }

    @Transactional(readOnly = true)
    public Vorschlag vorschlag(long turnierId) {
        Turnier t = service.turnier(turnierId);
        if (t.getVorjahrId() == null) return new Vorschlag(null, null, List.of());
        Turnier vorjahr = turniere.findById(t.getVorjahrId()).orElse(null);
        if (vorjahr == null) return new Vorschlag(null, null, List.of());
        Set<String> schonDa = new HashSet<>();
        teilnehmer.alleImTurnier(turnierId).forEach(x -> schonDa.add(schluessel(x.getSchuetze().getId(), x.getKlasse().getBogenklasse())));
        Map<String, Schuetzenstart> starts = new LinkedHashMap<>();
        for (Teilnehmer x : teilnehmer.alleImTurnier(vorjahr.getId())) {
            Schuetze s = x.getSchuetze();
            if (s.isGeloescht()) continue;
            String bogen = x.getKlasse().getBogenklasse();
            String k = schluessel(s.getId(), bogen);
            starts.putIfAbsent(k, new Schuetzenstart(s.getId(), s.getNachname() + ", " + s.getVorname(), s.vereinsname(),
                    bogen, bogenName(t, bogen), s.getGeschlecht(), s.getGeburtsdatum(), schonDa.contains(k)));
        }
        List<Schuetzenstart> liste = new ArrayList<>(starts.values());
        liste.sort(Comparator.comparing(Schuetzenstart::name, String.CASE_INSENSITIVE_ORDER));
        return new Vorschlag(vorjahr.getId(), vorjahr.getName() + ", " + TAG.format(vorjahr.getDatum()), liste);
    }

    /**
     * Meldet die gewählten Schützen mit ihrem Bogen vom Vorjahr. Klasse und Startgruppe ermittelt W2 wie bei jeder
     * Meldung. Wer nicht passt, bleibt ungemeldet und steht mit Grund im Ergebnis.
     */
    @Transactional(propagation = Propagation.NEVER)
    public List<Ergebnis> melden(long turnierId, List<Wahl> wahl) {
        if (wahl == null || wahl.isEmpty()) throw new IllegalArgumentException("Wer ist wieder gemeldet?");
        List<Ergebnis> out = new ArrayList<>();
        List<Long> angelegt = new ArrayList<>();
        for (Wahl w : wahl) {
            try {
                // Jede Meldung für sich, damit ein Fehler die anderen nicht zurücknimmt
                out.add(einzeln.execute(s -> {
                    Teilnehmer neu = service.anlegen(turnierId, new TeilnehmerService.Angaben(null, null, null, w.bogen(),
                            null, null, null, null, null, w.schuetzeId()), false);
                    angelegt.add(neu.getId());
                    return new Ergebnis(neu.getSchuetze().getNachname() + ", " + neu.getSchuetze().getVorname(),
                            neu.getKlasse().getName(), null);
                }));
            } catch (IllegalArgumentException | TeilnehmerService.MoeglicheDublette e) {
                out.add(new Ergebnis(name(turnierId, w.schuetzeId()), null, e.getMessage()));
            }
        }
        // Alle zusammen, erst dann ist klar, wie viele in jede Startgruppe gehören (14 M22 Fund P2)
        if (!angelegt.isEmpty()) einzeln.executeWithoutResult(s -> service.startgruppenVerteilen(turnierId, angelegt));
        return out;
    }

    private String name(long turnierId, long schuetzeId) {
        return vorschlag(turnierId).schuetzen().stream().filter(s -> s.schuetzeId() == schuetzeId)
                .map(Schuetzenstart::name).findFirst().orElse("Schütze " + schuetzeId);
    }

    /** Name des Bogens im Regelwerk des Turniers, sonst der Schlüssel. */
    static String bogenName(Turnier t, String bogen) {
        try {
            return t.regeln().bogenklasse(bogen).name();
        } catch (RuntimeException e) {
            return bogen;
        }
    }

    private static String schluessel(Long schuetzeId, String bogen) {
        return schuetzeId + "|" + bogen;
    }
}
