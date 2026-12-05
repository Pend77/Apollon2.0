package de.apollon.server.monitor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Server-Sent Events für den Monitor (04 Nr. 25, 07 Phase C). Alle zwei Sekunden rechnet der Server den Stand je
 * Turnier und Startgruppe neu, für die ein Monitor offen ist, und schickt ihn nur, wenn sich etwas geändert hat.
 * Alle 30 Sekunden kommt trotzdem ein Stand, damit die Uhr des Monitors mit dem Laptop gleich bleibt.
 * Die Monitorseite fragt bei Störung weiter selbst ab.
 */
@Component
public class MonitorStrom {

    private static final Logger LOG = LoggerFactory.getLogger(MonitorStrom.class);
    static final long ZEIT_ABGLEICH_MS = 30_000;

    /** Turnier und Startgruppe, null = alle Startgruppen. */
    record Schluessel(long turnierId, Integer durchgang) {
    }

    private static final class Abonnement {
        final List<SseEmitter> empfaenger = new CopyOnWriteArrayList<>();
        volatile MonitorService.Monitor zuletzt;
        volatile long zuletztGeschickt;
    }

    private final MonitorService service;
    private final Map<Schluessel, Abonnement> abos = new ConcurrentHashMap<>();

    public MonitorStrom(MonitorService service) {
        this.service = service;
    }

    /** Neuer Monitor. Er bekommt sofort den aktuellen Stand. */
    public SseEmitter abonnieren(long turnierId, Integer durchgang) {
        MonitorService.Monitor m = service.monitor(turnierId, durchgang);
        SseEmitter e = new SseEmitter(0L);
        Schluessel s = new Schluessel(turnierId, durchgang);
        Abonnement abo = abos.computeIfAbsent(s, k -> new Abonnement());
        abo.empfaenger.add(e);
        Runnable weg = () -> abmelden(s, e);
        e.onCompletion(weg);
        e.onTimeout(weg);
        e.onError(x -> weg.run());
        schicke(e, m, s);
        return e;
    }

    private void abmelden(Schluessel s, SseEmitter e) {
        Abonnement abo = abos.get(s);
        if (abo == null) return;
        abo.empfaenger.remove(e);
        if (abo.empfaenger.isEmpty()) abos.remove(s, abo);
    }

    /** Wie viele Monitore offen sind (für Tests und Station 5). */
    public int offen(long turnierId) {
        return abos.entrySet().stream().filter(x -> x.getKey().turnierId() == turnierId)
                .mapToInt(x -> x.getValue().empfaenger.size()).sum();
    }

    @Scheduled(fixedDelay = 2000, initialDelay = 2000)
    void takt() {
        long jetzt = System.currentTimeMillis();
        abos.forEach((s, abo) -> {
            MonitorService.Monitor m;
            try {
                m = service.monitor(s.turnierId(), s.durchgang());
            } catch (RuntimeException x) {
                // Turnier gelöscht oder Datenbank kurz nicht erreichbar: Monitore schließen, sie fragen dann selbst
                LOG.debug("Monitor {} nicht berechenbar: {}", s, x.getMessage());
                abo.empfaenger.forEach(SseEmitter::complete);
                abos.remove(s);
                return;
            }
            boolean geaendert = abo.zuletzt == null || !abo.zuletzt.equals(m.ohneZeit());
            if (geaendert || jetzt - abo.zuletztGeschickt >= ZEIT_ABGLEICH_MS) {
                abo.empfaenger.forEach(e -> schicke(e, m, s));
            }
        });
    }

    private void schicke(SseEmitter e, MonitorService.Monitor m, Schluessel s) {
        try {
            e.send(SseEmitter.event().name("monitor").data(m, MediaType.APPLICATION_JSON));
            Abonnement abo = abos.get(s);
            if (abo != null) {
                abo.zuletzt = m.ohneZeit();
                abo.zuletztGeschickt = System.currentTimeMillis();
            }
        } catch (IOException | IllegalStateException x) {
            abmelden(s, e);
        }
    }
}
