package de.apollon.server.stil;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Eigener Stil für Oberfläche und Monitor (22 N1). Er steht in der Datenbank und damit in jeder Sicherung. */
@Service
public class StilService {

    private static final Logger LOG = LoggerFactory.getLogger(StilService.class);

    public record Wahl(String wert, String text) {
    }

    /** Für die Seite „Stil“. */
    public record Angebot(Stil stil, Stil standard, List<Wahl> schriftarten, List<Wahl> stufen) {
    }

    /** @param token Farben und Schrift für die Vorschau, auch wenn sich etwas schlecht liest */
    public record Karte(List<String> probleme, Map<String, String> token) {
    }

    public record Pruefung(Karte oberflaeche, Karte monitor) {
    }

    private final JdbcTemplate jdbc;

    public StilService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public Angebot angebot() {
        return new Angebot(lesen(), Stil.STANDARD, java.util.Arrays.stream(Stil.Schriftart.values()).map(s -> new Wahl(s.name(), s.text)).toList(),
                java.util.Arrays.stream(Stil.Stufe.values()).map(s -> new Wahl(s.name(), s.text)).toList());
    }

    @Transactional(readOnly = true)
    public String css() {
        return StilCss.css(lesen());
    }

    public Pruefung pruefen(Stil stil) {
        Stil s = stil.geprueft();
        return new Pruefung(new Karte(StilCss.probleme(s.oberflaeche()), StilCss.token(s.oberflaeche())),
                new Karte(StilCss.probleme(s.monitor()), StilCss.token(s.monitor())));
    }

    /** Lehnt ab, was sich schlecht lesen lässt. Werte eines ausgeschalteten Stils zählen dabei nicht, sie sind nirgends zu sehen. */
    @Transactional
    public Stil speichern(Stil stil) {
        Stil s = stil.geprueft();
        List<String> probleme = new ArrayList<>();
        if (s.oberflaeche().eigen()) probleme.addAll(StilCss.probleme(s.oberflaeche()));
        if (s.monitor().eigen()) StilCss.probleme(s.monitor()).forEach(p -> probleme.add("Monitor, " + p));
        if (!probleme.isEmpty()) throw new IllegalArgumentException(String.join(" ", probleme));
        Stil.Oberflaeche o = s.oberflaeche();
        Stil.Monitor m = s.monitor();
        jdbc.update("UPDATE stil SET oberflaeche_eigen = ?, akzent = ?, grund = ?, schriftart = ?, stufe = ?, monitor_eigen = ?, monitor_grund = ?, "
                        + "monitor_karte = ?, monitor_text = ?, monitor_ueberschrift = ?, monitor_hervorhebung = ?, monitor_stufe = ? WHERE id = 1",
                o.eigen(), o.akzent(), o.grund(), o.schriftart().name(), o.stufe().name(), m.eigen(), m.grund(), m.karte(), m.text(), m.ueberschrift(),
                m.hervorhebung(), m.stufe().name());
        return s;
    }

    private Stil lesen() {
        try {
            return jdbc.query("SELECT * FROM stil WHERE id = 1", (rs, i) -> new Stil(
                    new Stil.Oberflaeche(rs.getBoolean("oberflaeche_eigen"), rs.getString("akzent"), rs.getString("grund"),
                            Stil.Schriftart.valueOf(rs.getString("schriftart")), Stil.Stufe.valueOf(rs.getString("stufe"))),
                    new Stil.Monitor(rs.getBoolean("monitor_eigen"), rs.getString("monitor_grund"), rs.getString("monitor_karte"), rs.getString("monitor_text"),
                            rs.getString("monitor_ueberschrift"), rs.getString("monitor_hervorhebung"), Stil.Stufe.valueOf(rs.getString("monitor_stufe")))))
                    .stream().findFirst().map(Stil::geprueft).orElse(Stil.STANDARD);
        } catch (IllegalArgumentException e) {
            // Eine zurückgespielte Sicherung kann von Hand geändert sein. Dann lieber der Standard als eine kaputte Oberfläche.
            LOG.warn("Der gespeicherte Stil ist unlesbar, es gilt der Standard.");
            return Stil.STANDARD;
        }
    }
}
