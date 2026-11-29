package de.apollon.server.abschluss;

import de.apollon.domain.export.CsvExport;
import de.apollon.domain.export.ExportVorlage;
import de.apollon.domain.finale.Endplatzierung;
import de.apollon.domain.mannschaft.Mannschaftsergebnis;
import de.apollon.domain.mannschaft.Mannschaftsregel;
import de.apollon.domain.mannschaft.Mannschaftswertung;
import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Wertungsschema;
import de.apollon.domain.wertung.Platzierung;
import de.apollon.server.ergebnis.Auswertung;
import de.apollon.server.finale.FinaleService;
import de.apollon.server.teilnehmer.Mannschaft;
import de.apollon.server.teilnehmer.MannschaftRepository;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Wizard 8 "Abschluss": Ergebnislisten, Siegerehrung, Export, Quali, Archivieren. */
@Service
@Transactional
public class ErgebnisService {

    public record Zeile(Integer platz, long teilnehmerId, String vorname, String nachname, String verein, int durchgang,
                        List<Integer> distanzen, int ringe, int zaehler1, int zaehler2, String kennzeichen,
                        boolean ausFinale, boolean vollstaendig) {
    }

    public record KlassenListe(int nummer, String name, String spoZiffer, boolean mitFinale, List<Zeile> zeilen) {
    }

    public record Mitglied(String name, Integer ringe, boolean gestrichen) {
    }

    public record MannschaftZeile(Integer platz, String name, String verein, List<Mitglied> mitglieder, Integer ringe,
                                  Integer zaehler1, Integer zaehler2, boolean geplatzt) {
    }

    public record MannschaftListe(String titel, List<MannschaftZeile> zeilen) {
    }

    public record Quali(String klasse, Integer qualiRinge, Integer qualiAnzahl, List<String> namen) {
    }

    public record Ergebnisse(String turnier, String gesamttitel, String typBezeichnung, java.time.LocalDate datum, String ort,
                             String zaehler1, String zaehler2, int durchgaenge, boolean meisterschaft, boolean abgeschlossen,
                             List<KlassenListe> klassen, List<MannschaftListe> mannschaften, List<Quali> qualifikation) {
    }

    private final TurnierRepository turniere;
    private final Auswertung auswertung;
    private final FinaleService finale;
    private final MannschaftRepository mannschaften;
    private final JdbcTemplate jdbc;

    public ErgebnisService(TurnierRepository turniere, Auswertung auswertung, FinaleService finale,
                           MannschaftRepository mannschaften, JdbcTemplate jdbc) {
        this.turniere = turniere;
        this.auswertung = auswertung;
        this.finale = finale;
        this.mannschaften = mannschaften;
        this.jdbc = jdbc;
    }

    /** @param durchgang null = gesamt, sonst nur die Schützen dieses Durchgangs */
    @Transactional(readOnly = true)
    public Ergebnisse ergebnisse(long turnierId, Integer durchgang) {
        Turnier t = turnier(turnierId);
        Map<Long, Auswertung.Stand> staende = new HashMap<>(auswertung.staende(turnierId));
        if (durchgang != null) staende.values().removeIf(s -> s.teilnehmer().getDurchgang() != durchgang);

        List<KlassenListe> klassen = new ArrayList<>();
        List<Quali> quali = new ArrayList<>();
        for (Klasse k : t.getKlassen()) {
            List<Auswertung.Rang> rangliste = auswertung.rangliste(t, k, staende, true);
            if (rangliste.isEmpty()) continue;
            Map<String, Auswertung.Stand> nachId = rangliste.stream()
                    .collect(Collectors.toMap(r -> r.platzierung().eintrag().id(), Auswertung.Rang::stand));
            boolean mitFinale = t.isFinale() && k.getFinalEinzel() > 0 && durchgang == null;
            Map<String, Integer> finalPlaetze = new HashMap<>();
            if (mitFinale) finale.finalPlaetze(k).forEach((id, p) -> finalPlaetze.put(String.valueOf(id), p));
            List<Platzierung> platzierungen = rangliste.stream().map(Auswertung.Rang::platzierung).toList();
            List<Zeile> zeilen = Endplatzierung.zusammenfuehren(platzierungen, finalPlaetze).stream().map(z -> {
                Auswertung.Stand s = nachId.get(z.quali().eintrag().id());
                Teilnehmer x = s.teilnehmer();
                Ergebnis summe = s.summe();
                return new Zeile(z.platz(), x.getId(), x.getSchuetze().getVorname(), x.getSchuetze().getNachname(),
                        x.getSchuetze().vereinsname(), x.getDurchgang(),
                        s.distanzen().values().stream().map(Ergebnis::ringe).toList(), summe.ringe(), summe.zaehler1(),
                        summe.zaehler2(), z.quali().kennzeichen(), z.ausFinale(), s.vollstaendig());
            }).toList();
            klassen.add(new KlassenListe(k.getNummer(), k.getName(), k.getSpoZiffer(), !finalPlaetze.isEmpty(), zeilen));
            if (t.isMeisterschaft()) quali.add(quali(k, zeilen));
        }
        return new Ergebnisse(t.getName(), t.getGesamttitel(), t.getTyp().bezeichnung(), t.getDatum(), t.getOrt(),
                t.getTyp().schema().zaehler1(), t.getTyp().schema().zaehler2(), t.getDurchgaenge(), t.isMeisterschaft(),
                t.isAbgeschlossen(), klassen, t.isMannschaften() ? mannschaftslisten(t, staende) : List.of(), quali);
    }

    /**
     * Weitermeldung zur nächsten Meisterschaft (Funktionslandkarte 18.3): wer die Quali-Ringzahl erreicht,
     * höchstens so viele wie Quali-Plätze. Ohne Angaben gilt keine Grenze.
     */
    private static Quali quali(Klasse k, List<Zeile> zeilen) {
        List<String> namen = zeilen.stream()
                .filter(z -> z.vollstaendig() && z.platz() != null)
                .filter(z -> k.getQualiRinge() == null || z.ringe() >= k.getQualiRinge())
                .limit(k.getQualiAnzahl() == null ? Long.MAX_VALUE : k.getQualiAnzahl())
                .map(z -> z.vorname() + " " + z.nachname()).toList();
        return new Quali(k.getName(), k.getQualiRinge(), k.getQualiAnzahl(), namen);
    }

    /** Mannschaftswertung je Klasse. Automatische Vereinsmannschaften bilden eine eigene Liste je Bogenart. */
    private List<MannschaftListe> mannschaftslisten(Turnier t, Map<Long, Auswertung.Stand> staende) {
        Wertungsschema schema = t.getTyp().schema();
        Map<String, List<MannschaftZeile>> gruppen = new LinkedHashMap<>();
        for (Mannschaft m : mannschaften.alleImTurnier(t.getId())) {
            Mannschaftsregel regel = m.isAutomatisch() || t.getMannschaftsregel() == null
                    ? Mannschaftsregel.SPO : Mannschaftsregel.vonSchluessel(t.getMannschaftsregel());
            List<Teilnehmer> mitglieder = m.getMitglieder().stream().filter(x -> !x.isAbmeldungMannschaft()).toList();
            if (mitglieder.isEmpty() || mitglieder.size() > regel.maxSchuetzen()) continue;
            if (mitglieder.stream().noneMatch(x -> staende.containsKey(x.getId()))) continue;
            Mannschaftsergebnis e = mitglieder.size() < regel.minSchuetzen()
                    ? new Mannschaftsergebnis(Mannschaftsergebnis.Status.GEPLATZT, null, List.of(), List.of())
                    : Mannschaftswertung.werte(mitglieder.stream().map(x -> {
                        Auswertung.Stand s = staende.get(x.getId());
                        return new Mannschaftswertung.Mitglied(String.valueOf(x.getId()), s != null && s.vollstaendig() ? s.summe() : null);
                    }).toList(), regel, schema);
            List<Mitglied> mz = mitglieder.stream().map(x -> {
                Auswertung.Stand s = staende.get(x.getId());
                return new Mitglied(x.anzeigename(), s != null && s.vollstaendig() ? s.summe().ringe() : null,
                        e.gestrichen().contains(String.valueOf(x.getId())));
            }).toList();
            String gruppe = m.isAutomatisch() ? "Vereinsmannschaften " + m.getKlasse().getBogenart().bezeichnung() : m.getKlasse().getName();
            gruppen.computeIfAbsent(gruppe, g -> new ArrayList<>()).add(new MannschaftZeile(null, m.getName(),
                    m.getVerein() == null ? null : m.getVerein().getName(), mz,
                    e.geplatzt() ? null : e.summe().ringe(), e.geplatzt() ? null : e.summe().zaehler1(),
                    e.geplatzt() ? null : e.summe().zaehler2(), e.geplatzt()));
        }
        List<MannschaftListe> out = new ArrayList<>();
        gruppen.forEach((titel, zeilen) -> {
            List<MannschaftZeile> sortiert = new ArrayList<>(zeilen);
            Comparator<MannschaftZeile> c = (a, b) -> {
                if (a.geplatzt() != b.geplatzt()) return a.geplatzt() ? 1 : -1;
                if (a.geplatzt()) return 0;
                return schema.vergleiche(new Ergebnis(b.ringe(), b.zaehler1(), b.zaehler2()), new Ergebnis(a.ringe(), a.zaehler1(), a.zaehler2()));
            };
            sortiert.sort(c);
            List<MannschaftZeile> mitPlatz = new ArrayList<>();
            for (int i = 0; i < sortiert.size(); i++) {
                MannschaftZeile z = sortiert.get(i);
                Integer platz = z.geplatzt() ? null
                        : (i > 0 && c.compare(sortiert.get(i - 1), z) == 0 ? mitPlatz.get(i - 1).platz() : i + 1);
                mitPlatz.add(new MannschaftZeile(platz, z.name(), z.verein(), z.mitglieder(), z.ringe(), z.zaehler1(), z.zaehler2(), z.geplatzt()));
            }
            out.add(new MannschaftListe(titel, mitPlatz));
        });
        return out;
    }

    /** CSV mit den Spalten des alten Apollon-Excel-Exports (Handbuch 13.2.4), Windows-Zeichensatz für deutsches Excel. */
    @Transactional(readOnly = true)
    public byte[] csv(long turnierId) {
        Turnier t = turnier(turnierId);
        Ergebnisse e = ergebnisse(turnierId, null);
        Map<Long, Auswertung.Stand> staende = auswertung.staende(turnierId);
        List<Map<String, Object>> zeilen = new ArrayList<>();
        for (KlassenListe k : e.klassen()) {
            Klasse klasse = t.klasse(k.nummer());
            for (Zeile z : k.zeilen()) {
                Teilnehmer x = staende.get(z.teilnehmerId()).teilnehmer();
                var s = x.getSchuetze();
                Map<String, Object> m = new HashMap<>();
                m.put("startplatz", x.startplatz() == null ? null : x.startplatz().toString());
                m.put("startnummer", x.getStartnummer());
                m.put("name", s.getNachname() + ", " + s.getVorname());
                m.put("vorname", s.getVorname());
                m.put("nachname", s.getNachname());
                m.put("verein", s.vereinsname());
                m.put("vereinsnummer", s.getVerein() == null ? null : s.getVerein().getVereinsnummer());
                m.put("land", s.getVerein() == null ? null : s.getVerein().getLandesverband());
                m.put("klasse_nr", klasse.getNummer());
                m.put("klasse_name", klasse.getName());
                m.put("spo_ziffer", klasse.getSpoZiffer());
                m.put("passnummer", s.getPassnummer());
                m.put("geburtsdatum", s.getGeburtsdatum());
                for (int d = 1; d <= z.distanzen().size(); d++) m.put("ringe_" + d, z.distanzen().get(d - 1));
                m.put("ringe_gesamt", z.ringe());
                m.put("zaehler1_gesamt", z.zaehler1());
                m.put("zaehler2_gesamt", z.zaehler2());
                m.put("rang", z.platz());
                zeilen.add(m);
            }
        }
        ExportVorlage v = ExportVorlage.apollonEinzel();
        return CsvExport.schreibe(v, zeilen).getBytes(Charset.forName(v.zeichensatz()));
    }

    /** Vollsicherung der ganzen Datenbank als ZIP (Funktionslandkarte 17). */
    public Path sicherung() throws java.io.IOException {
        Path ziel = Files.createTempFile("apollon-sicherung-", ".zip");
        Files.delete(ziel);
        jdbc.execute("BACKUP TO '" + ziel.toString().replace("'", "''") + "'");
        return ziel;
    }

    public void abschliessen(long turnierId, boolean abgeschlossen) {
        turnier(turnierId).setAbgeschlossen(abgeschlossen);
    }

    private Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }
}
