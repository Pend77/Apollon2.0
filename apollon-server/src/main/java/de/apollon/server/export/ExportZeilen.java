package de.apollon.server.export;

import de.apollon.domain.export.ExportVorlage;
import de.apollon.domain.export.ExportVorlage.Zeilenart;
import de.apollon.domain.model.Geschlecht;
import de.apollon.server.abschluss.ErgebnisService;
import de.apollon.server.abschluss.ErgebnisService.Ergebnisse;
import de.apollon.server.abschluss.ErgebnisService.KlassenListe;
import de.apollon.server.abschluss.ErgebnisService.MannschaftListe;
import de.apollon.server.abschluss.ErgebnisService.MannschaftZeile;
import de.apollon.server.abschluss.ErgebnisService.Zeile;
import de.apollon.server.stamm.Verein;
import de.apollon.server.teilnehmer.Mannschaft;
import de.apollon.server.teilnehmer.MannschaftRepository;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.teilnehmer.TeilnehmerRepository;
import de.apollon.server.turnier.Klasse;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Füllt die Felder aus {@link de.apollon.domain.export.Feldkatalog} aus der Ergebnisliste, in deren Reihenfolge.
 * Wer dem Katalog ein Feld gibt, füllt es hier, sonst schlägt der Test dazu fehl.
 */
@Component
public class ExportZeilen {

    private final ErgebnisService ergebnisse;
    private final TeilnehmerRepository teilnehmer;
    private final MannschaftRepository mannschaften;

    ExportZeilen(ErgebnisService ergebnisse, TeilnehmerRepository teilnehmer, MannschaftRepository mannschaften) {
        this.ergebnisse = ergebnisse;
        this.teilnehmer = teilnehmer;
        this.mannschaften = mannschaften;
    }

    /** @param mitAbgemeldeten bei Schützen: Abgemeldete ohne Platz und Ringe am Ende ihrer Klasse */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> zeilen(long turnierId, Zeilenart art, boolean mitAbgemeldeten) {
        Ergebnisse e = ergebnisse.ergebnisse(turnierId, null);
        return art == Zeilenart.MANNSCHAFT ? mannschaftszeilen(turnierId, e) : einzelzeilen(turnierId, e, mitAbgemeldeten);
    }

    private List<Map<String, Object>> einzelzeilen(long turnierId, Ergebnisse e, boolean mitAbgemeldeten) {
        Map<Long, Teilnehmer> nachId = new LinkedHashMap<>();
        for (Teilnehmer x : teilnehmer.alleImTurnier(turnierId)) nachId.put(x.getId(), x);
        Map<Integer, List<Map<String, Object>>> jeKlasse = new LinkedHashMap<>();
        for (KlassenListe k : e.klassen()) {
            for (Zeile z : k.zeilen()) {
                Teilnehmer x = nachId.get(z.teilnehmerId());
                Map<String, Object> m = person(x, x.getTurnier().klasse(k.nummer()));
                for (int d = 1; d <= z.distanzen().size(); d++) m.put("ringe_" + d, z.distanzen().get(d - 1));
                m.put("ringe_gesamt", z.ringe());
                m.put("zaehler1_gesamt", z.zaehler1());
                m.put("zaehler2_gesamt", z.zaehler2());
                m.put("zaehler3_gesamt", e.zaehler3() == null ? null : z.zaehler3());
                m.put("rang", z.platz());
                jeKlasse.computeIfAbsent(k.nummer(), n -> new ArrayList<>()).add(m);
            }
        }
        if (mitAbgemeldeten) {
            nachId.values().stream().filter(Teilnehmer::isAbmeldungEinzel).forEach(x ->
                    jeKlasse.computeIfAbsent(x.getKlasse().getNummer(), n -> new ArrayList<>()).add(person(x, x.getKlasse())));
        }
        return jeKlasse.values().stream().flatMap(List::stream).toList();
    }

    private static Map<String, Object> person(Teilnehmer x, Klasse klasse) {
        Map<String, Object> m = new HashMap<>();
        m.put("startplatz", x.startplatz() == null ? null : x.startplatz().toString());
        m.put("startnummer", x.getStartnummer());
        m.put("startgruppe", x.getDurchgang());
        m.put("name", x.nachname() + ", " + x.vorname());
        m.put("vorname", x.vorname());
        m.put("nachname", x.nachname());
        m.put("geschlecht", geschlecht(x.getSchuetze().getGeschlecht()));
        m.put("geburtsdatum", x.getSchuetze().getGeburtsdatum());
        m.put("passnummer", x.getSchuetze().getPassnummer());
        m.put("verein", x.vereinsname());
        verein(m, x.verein());
        klasse(m, "", klasse);
        m.put("bogen", x.getTurnier().regeln().bogenklasse(klasse.kennung().bogenklasse()).name());
        m.put("nation", x.getTurnier().nation(x));
        m.put("abmeldung_einzel", x.isAbmeldungEinzel());
        m.put("abmeldung_mannschaft", x.isAbmeldungMannschaft());
        return m;
    }

    private List<Map<String, Object>> mannschaftszeilen(long turnierId, Ergebnisse e) {
        Map<Long, Mannschaft> nachId = mannschaften.jedeArtImTurnier(turnierId).stream()
                .collect(Collectors.toMap(Mannschaft::getId, Function.identity()));
        List<Map<String, Object>> zeilen = new ArrayList<>();
        for (MannschaftListe l : e.mannschaften()) {
            for (MannschaftZeile z : l.zeilen()) {
                Mannschaft t = nachId.get(z.id());
                Map<String, Object> m = new HashMap<>();
                m.put("rang", z.platz());
                m.put("mannschaft", z.name());
                m.put("verein", z.verein());
                if (t.getArt() == Mannschaft.Art.MIXED) vereine(m, t);
                else verein(m, t.getVerein());
                // Früher gebildete Vereinsmannschaften mischen alle Klassen eines Bogens, dort steht nur der Name der Liste
                if (t.getArt() != Mannschaft.Art.FUENFER && (!t.isAutomatisch() || t.isJeKlasse() || t.getArt() == Mannschaft.Art.MIXED)) klasse(m, "", t.getKlasse());
                m.put("klasse_name", l.titel());
                m.put("ringe_gesamt", z.ringe());
                m.put("zaehler1_gesamt", z.zaehler1());
                m.put("zaehler2_gesamt", z.zaehler2());
                m.put("zaehler3_gesamt", e.zaehler3() == null ? null : z.zaehler3());
                // Komma wie in der Ergebnisliste, damit Excel die Zahl erkennt
                m.put("ringe_gewichtet", z.punkte());
                m.put("mitglieder", z.mitglieder().stream().map(ErgebnisService.Mitglied::name).collect(Collectors.joining(", ")));
                // Dieselben Schützen in derselben Reihenfolge wie in der Ergebnisliste
                List<Teilnehmer> schuetzen = t.getMitglieder().stream().filter(x -> !x.isAbmeldungMannschaft()).toList();
                for (int i = 0; i < schuetzen.size() && i < ExportVorlage.MITGLIEDER; i++) {
                    Teilnehmer x = schuetzen.get(i);
                    String p = "m" + (i + 1) + "_";
                    m.put(p + "name", x.nachname() + ", " + x.vorname());
                    m.put(p + "vorname", x.vorname());
                    m.put(p + "nachname", x.nachname());
                    m.put(p + "passnummer", x.getSchuetze().getPassnummer());
                    m.put(p + "geburtsdatum", x.getSchuetze().getGeburtsdatum());
                    m.put(p + "ringe", z.mitglieder().get(i).ringe());
                    m.put(p + "gestrichen", z.mitglieder().get(i).gestrichen());
                    klasse(m, p, x.getKlasse());
                }
                zeilen.add(m);
            }
        }
        return zeilen;
    }

    private static void klasse(Map<String, Object> m, String vorsatz, Klasse k) {
        m.put(vorsatz + "klasse_nr", k.getNummer());
        m.put(vorsatz + "klasse_name", k.getName());
        m.put(vorsatz + "spo_ziffer", k.getSpoZiffer());
    }

    /** Nummer und Land beider Vereine eines Mixed-Teams (04 Nr. 90), in der Reihenfolge der Vereinsnamen. */
    private static void vereine(Map<String, Object> m, Mannschaft t) {
        List<Verein> v = t.getMitglieder().stream().map(Teilnehmer::verein).filter(java.util.Objects::nonNull).distinct().toList();
        // Fehlt eine Nummer, zeigt der Strich, zu welchem Verein die andere gehört
        boolean nummern = v.stream().anyMatch(x -> x.getVereinsnummer() != null);
        m.put("vereinsnummer", !nummern ? null : v.stream().map(x -> x.getVereinsnummer() == null ? "-" : x.getVereinsnummer())
                .collect(Collectors.joining(" / ")));
        String land = v.stream().map(Verein::getLandesverband).filter(java.util.Objects::nonNull).distinct().collect(Collectors.joining(" / "));
        m.put("land", land.isEmpty() ? null : land);
    }

    private static void verein(Map<String, Object> m, Verein v) {
        m.put("vereinsnummer", v == null ? null : v.getVereinsnummer());
        m.put("land", v == null ? null : v.getLandesverband());
    }

    /** Wie in der Meldeliste und der Meldedatei, damit W2 die Datei wieder lesen kann. */
    private static String geschlecht(Geschlecht g) {
        return g == null ? null : g == Geschlecht.WEIBLICH ? "w" : g == Geschlecht.MAENNLICH ? "m" : null;
    }
}
