package de.apollon.server.ausschreibung;

import de.apollon.domain.ausschreibung.Ausschreibung;
import de.apollon.domain.ausschreibung.AusschreibungText;
import de.apollon.domain.ausschreibung.Ausschreibungsdaten;
import de.apollon.domain.mannschaft.Mannschaftsregel;
import de.apollon.server.turnier.Durchgang;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Ausschreibung eines Turniers als Vorschau, Text- und Word-Datei (11 L3). Sie entsteht nur aus den Einstellungen des
 * Turniers und den Angaben der Seite, nie aus Teilnehmern. Namen und Geburtsdaten von Schützen können so nicht hinein.
 */
@Service
@Transactional
public class AusschreibungService {

    /** Was gilt, wenn ein Feld leer bleibt. Nur die Ehrung ist ein Vorschlag, den das Büro übernehmen muss. */
    public record Vorschlag(String angesprochen, BigDecimal startgeld, BigDecimal einspruchsgebuehr, String bankverbindung,
                            String auszeichnung, String vorbehalt) {
    }

    /** @param offen Pflichtangaben nach SpO 0.7.6.1, die noch fehlen */
    public record Seite(String turnier, AusschreibungAngaben angaben, Vorschlag vorschlag, String titel,
                        List<Ausschreibung.Abschnitt> abschnitte, List<String> offen) {
    }

    private final TurnierRepository turniere;
    private final JdbcTemplate jdbc;

    public AusschreibungService(TurnierRepository turniere, JdbcTemplate jdbc) {
        this.turniere = turniere;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public Seite seite(long turnierId) {
        Turnier t = turnier(turnierId);
        AusschreibungAngaben a = angaben(turnierId);
        Ausschreibung fertig = Ausschreibung.baue(daten(t, a));
        return new Seite(t.getName(), a, new Vorschlag(Ausschreibung.angesprochenVorschlag(t.isMeisterschaft(), t.getEbene()),
                startgeld(t), t.regeln().einspruchsgebuehr().orElse(null), t.getBankverbindung(),
                Ausschreibung.AUSZEICHNUNG_VORSCHLAG, Ausschreibung.VORBEHALT_VORSCHLAG),
                fertig.titel(), fertig.abschnitte(), fertig.offen());
    }

    public Seite speichern(long turnierId, AusschreibungAngaben neu) {
        turnier(turnierId);
        ablegen(turnierId, neu);
        return seite(turnierId);
    }

    /** Auch beim Anlegen aus einer Vorlage. */
    public void ablegen(long turnierId, AusschreibungAngaben neu) {
        AusschreibungAngaben a = (neu == null ? AusschreibungAngaben.LEER : neu).geprueft();
        jdbc.update("MERGE INTO ausschreibung (turnier_id, anschrift, ansprechpartner, angesprochen, sportstaette, startgeld, "
                        + "einspruchsgebuehr, ummeldegebuehr, meldeschluss, meldeweg, bankverbindung, auszeichnung, vorbehalt) "
                        + "KEY (turnier_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                turnierId, a.anschrift(), a.ansprechpartner(), a.angesprochen(), a.sportstaette(), a.startgeld(),
                a.einspruchsgebuehr(), a.ummeldegebuehr(), a.meldeschluss(), a.meldeweg(), a.bankverbindung(),
                a.auszeichnung(), a.vorbehalt());
    }

    /** Leer, solange das Büro nichts eingetragen hat. */
    @Transactional(readOnly = true)
    public AusschreibungAngaben angaben(long turnierId) {
        return jdbc.query("SELECT * FROM ausschreibung WHERE turnier_id = ?", rs -> rs.next()
                ? new AusschreibungAngaben(rs.getString("anschrift"), rs.getString("ansprechpartner"),
                rs.getString("angesprochen"), rs.getString("sportstaette"), rs.getBigDecimal("startgeld"),
                rs.getBigDecimal("einspruchsgebuehr"), rs.getBigDecimal("ummeldegebuehr"),
                rs.getObject("meldeschluss", java.time.LocalDate.class), rs.getString("meldeweg"),
                rs.getString("bankverbindung"), rs.getString("auszeichnung"), rs.getString("vorbehalt"))
                : AusschreibungAngaben.LEER, turnierId);
    }

    @Transactional(readOnly = true)
    public byte[] text(long turnierId) {
        return AusschreibungText.datei(fertig(turnierId));
    }

    @Transactional(readOnly = true)
    public byte[] word(long turnierId) {
        return AusschreibungDocx.datei(fertig(turnierId));
    }

    @Transactional(readOnly = true)
    public String dateiname(long turnierId, String endung) {
        return ("Ausschreibung " + turnier(turnierId).getName()).replaceAll("[\\\\/:*?\"<>|]", " ").replaceAll("\\s+", " ").trim() + endung;
    }

    private Ausschreibung fertig(long turnierId) {
        Turnier t = turnier(turnierId);
        return Ausschreibung.baue(daten(t, angaben(turnierId)));
    }

    private static Ausschreibungsdaten daten(Turnier t, AusschreibungAngaben a) {
        var regeln = t.regeln();
        var runde = t.runde();
        boolean finale = t.isFinale();
        List<Ausschreibungsdaten.Startgruppe> gruppen = t.getDurchgangsplan().stream()
                .sorted(java.util.Comparator.comparingInt(Durchgang::getNummer))
                .map(d -> new Ausschreibungsdaten.Startgruppe(d.getNummer(), d.getDatum(),
                        d.getStartzeit() == null ? null : d.getStartzeit().toLocalTime(),
                        t.getKlassen().stream().filter(k -> Objects.equals(k.getDurchgang(), d.getNummer()))
                                .map(Klasse::getName).toList())).toList();
        List<Ausschreibungsdaten.Klasse> klassen = t.getKlassen().stream().map(k -> {
            var v = regeln.vorgabe(runde, k.kennung(), t.isMeisterschaft());
            var wahl = regeln.auflagen(runde, k.kennung(), t.isMeisterschaft());
            String entfernung = v.map(x -> x.entfernungMeter() + " " + runde.einheit().kurz())
                    .orElseGet(() -> regeln.pflock(runde, k.kennung()).map(p -> "Pflock " + p.bezeichnung()).orElse(null));
            String auflage = wahl.isEmpty() ? null : String.join(" oder ", wahl.stream().map(x -> x.bezeichnung()).toList());
            return new Ausschreibungsdaten.Klasse(k.getName(), entfernung, auflage, k.getPlaetze(), k.getZulassungRinge(),
                    k.getFinalEinzel());
        }).toList();
        String mannschaften = !t.isMannschaften() ? null
                : Mannschaftsregel.vonSchluessel(t.getMannschaftsregel()).bezeichnung() + ".";
        return new Ausschreibungsdaten(t.getName(), t.getRegelwerk().bezeichnung(), runde.name(), t.isMeisterschaft(),
                t.getEbene(), t.getVeranstalter(), a.anschrift(), a.ansprechpartner(), a.angesprochen(), t.getDatum(),
                t.getOrt(), a.sportstaette(), gruppen, t.getDistanzen(), runde.pfeileProDistanz(), runde.pfeileProPasse(),
                regeln.schiesszeit(runde).orElse(null), klassen, t.plaetzeGesamt(), t.isPlaetzeJeKlasse(), finale,
                mannschaften, a.startgeld() != null ? a.startgeld() : startgeld(t), a.einspruchsgebuehr(),
                regeln.einspruchsgebuehr().orElse(null), a.ummeldegebuehr(), a.meldeschluss(), a.meldeweg(),
                a.bankverbindung() != null ? a.bankverbindung() : t.getBankverbindung(), a.auszeichnung(), a.vorbehalt(),
                t.getEinladungText(), regeln.regelverweis());
    }

    /** Startgeld aus W1, wenn es für alle Klassen gleich ist. */
    private static BigDecimal startgeld(Turnier t) {
        List<BigDecimal> werte = t.getKlassen().stream().map(Klasse::getStartgeld).toList();
        if (werte.isEmpty() || werte.contains(null)) return null;
        return werte.stream().allMatch(w -> w.compareTo(werte.get(0)) == 0) ? werte.get(0) : null;
    }

    private Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }
}
