package de.apollon.server.api;

import de.apollon.domain.monitor.Monitoransicht;
import de.apollon.server.monitor.MonitorService;
import de.apollon.server.monitor.MonitorStrom;
import de.apollon.server.turnier.Turnier;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Arrays;
import java.util.List;

/** Live-Anzeige für Beamer oder Fernseher (ersetzt Apollon Monitor, 07 Phase C). */
@RestController
@RequestMapping("/api/turnier/{turnierId}/monitor")
class MonitorController {

    private final MonitorService service;
    private final MonitorStrom strom;

    MonitorController(MonitorService service, MonitorStrom strom) {
        this.service = service;
        this.strom = strom;
    }

    /** Einstellungen aus Station 5. */
    record Einstellung(Monitoransicht ansicht, String meldung, int tempo, boolean naechsteStartgruppe) {
    }

    record AnsichtWahl(Monitoransicht wert, String text) {
    }

    record EinstellungDaten(Einstellung einstellung, List<AnsichtWahl> ansichten, int offen) {
    }

    /** Stand für einen Abruf. Rückfall, wenn der Strom nicht geht. */
    @GetMapping
    MonitorService.Monitor monitor(@PathVariable long turnierId, @RequestParam(required = false) Integer durchgang) {
        return service.monitor(turnierId, durchgang);
    }

    /** Server-Sent Events: der erste Stand sofort, danach bei jeder Änderung (04 Nr. 25). */
    @GetMapping(path = "/strom", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    SseEmitter strom(@PathVariable long turnierId, @RequestParam(required = false) Integer durchgang) {
        return strom.abonnieren(turnierId, durchgang);
    }

    @GetMapping("/einstellung")
    @Transactional(readOnly = true)
    EinstellungDaten einstellung(@PathVariable long turnierId) {
        return daten(service.turnier(turnierId), turnierId);
    }

    /** „Was soll der Monitor zeigen?“ und „Welche Meldung soll eingeblendet werden?“ (07 C1.3) */
    @PutMapping("/einstellung")
    @Transactional
    EinstellungDaten einstellen(@PathVariable long turnierId, @RequestBody Einstellung e) {
        Turnier t = service.turnier(turnierId);
        t.setMonitor(e.ansicht(), e.meldung(), e.tempo() == 0 ? t.getMonitorTempo() : e.tempo(), e.naechsteStartgruppe());
        return daten(t, turnierId);
    }

    private EinstellungDaten daten(Turnier t, long turnierId) {
        Monitoransicht a = t.getMonitorAnsicht() == null ? Monitoransicht.AUTOMATISCH : t.getMonitorAnsicht();
        return new EinstellungDaten(new Einstellung(a, t.getMonitorMeldung(), t.getMonitorTempo(), t.isMonitorNaechste()),
                Arrays.stream(Monitoransicht.values()).map(x -> new AnsichtWahl(x, x.bezeichnung())).toList(),
                strom.offen(turnierId));
    }
}
