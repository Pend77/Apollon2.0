package de.apollon.server.abschluss;

import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Nationen;
import de.apollon.domain.wertung.Laendervergleich;
import de.apollon.domain.wertung.Laendervergleich.Start;
import de.apollon.server.logo.LogoService;
import de.apollon.server.pdf.PdfDokument;
import de.apollon.server.pdf.PdfTabelle;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.teilnehmer.TeilnehmerRepository;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

import static de.apollon.server.pdf.PdfTabelle.text;
import static de.apollon.server.pdf.PdfTabelle.zahl;

/**
 * Ländervergleich in Station 8 (14 M16, Regel in {@link Laendervergleich}). Es zählt der Landesverband des Vereins, bei
 * internationalen Turnieren die Nation. Gaststarter und unvollständige Ergebnisse zählen nicht.
 */
@Service
@Transactional(readOnly = true)
public class LaendervergleichService {

    /** @param name ausgeschriebener Name, gleich dem Kürzel, wenn keiner bekannt ist */
    public record Zeile(Integer platz, String verband, String name, String flagge, int schuetzen, int gewertet,
                        int ringe, int zaehler1, int zaehler2, int zaehler3) {
    }

    /** @param gezaehlt wie viele Schützen je Verband zählen, null = alle */
    public record Klasse(int nummer, String name, Integer gezaehlt, List<Zeile> zeilen) {
    }

    /**
     * @param hoechstens   so viele Schützen hat der größte Verband in einer Klasse, für die Auswahl
     * @param ohneVerband  Vereine ohne Landesverband oder Schützen ohne Nation, die deshalb nicht zählen
     */
    public record Daten(boolean international, int hoechstens, String zaehler1, String zaehler2, String zaehler3,
                        List<Klasse> klassen, List<String> ohneVerband) {
    }

    private final TurnierRepository turniere;
    private final TeilnehmerRepository teilnehmer;
    private final ErgebnisService ergebnisse;
    private final LogoService logos;
    private final JdbcTemplate jdbc;

    public LaendervergleichService(TurnierRepository turniere, TeilnehmerRepository teilnehmer, ErgebnisService ergebnisse,
                                   LogoService logos, JdbcTemplate jdbc) {
        this.turniere = turniere;
        this.teilnehmer = teilnehmer;
        this.ergebnisse = ergebnisse;
        this.logos = logos;
        this.jdbc = jdbc;
    }

    /** @param anzahl null = Vorschlag je Klasse (kleinste gemeinsame Zahl), 0 = alle, sonst die besten n */
    public Daten daten(long turnierId, Integer anzahl) {
        if (anzahl != null && anzahl < 0) throw new IllegalArgumentException("Wie viele Schützen je Klasse zählen?");
        Turnier t = turniere.findById(turnierId).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
        Map<Long, Teilnehmer> nachId = teilnehmer.alleImTurnier(turnierId).stream().collect(Collectors.toMap(Teilnehmer::getId, Function.identity()));
        Map<String, String> namen = new HashMap<>();
        if (t.isInternational()) Nationen.alle().forEach(n -> namen.put(n.ioc(), n.name()));
        else jdbc.query("SELECT kuerzel, name FROM landesverband", rs -> { namen.put(rs.getString(1), rs.getString(2)); });

        TreeSet<String> ohne = new TreeSet<>();
        List<Klasse> klassen = new ArrayList<>();
        int hoechstens = 0;
        for (ErgebnisService.KlassenListe k : ergebnisse.ergebnisse(turnierId, null).klassen()) {
            List<Start> starts = new ArrayList<>();
            for (ErgebnisService.Zeile z : k.zeilen()) {
                if (!z.vollstaendig() || z.gaststarter()) continue;
                Teilnehmer x = nachId.get(z.teilnehmerId());
                String verband = t.isInternational() ? t.nation(x) : x.verein() == null ? null : x.verein().getLandesverband();
                if (verband == null) ohne.add(t.isInternational() || x.verein() == null ? x.nachname() + ", " + x.vorname() : x.vereinsname());
                else starts.add(new Start(verband, new Ergebnis(z.ringe(), z.zaehler1(), z.zaehler2(), z.zaehler3())));
            }
            if (starts.isEmpty()) continue;
            Integer n = anzahl == null ? Integer.valueOf(Laendervergleich.vorschlag(starts).getAsInt()) : anzahl == 0 ? null : anzahl;
            List<Zeile> zeilen = Laendervergleich.berechne(t.gleichstand(), starts, n).stream().map(z -> new Zeile(z.platz(), z.verband(),
                    namen.getOrDefault(z.verband(), z.verband()), t.isInternational() ? Nationen.flagge(z.verband()) : null, z.schuetzen(), z.gewertet(),
                    z.summe().ringe(), z.summe().zaehler1(), z.summe().zaehler2(), z.summe().zaehler3())).toList();
            hoechstens = Math.max(hoechstens, zeilen.stream().mapToInt(Zeile::schuetzen).max().orElse(0));
            klassen.add(new Klasse(k.nummer(), k.name(), n, zeilen));
        }
        return new Daten(t.isInternational(), hoechstens, t.gleichstand().bezeichnung(1), t.gleichstand().bezeichnung(2),
                t.gleichstand().bezeichnung(3), klassen, List.copyOf(ohne));
    }

    public byte[] pdf(long turnierId, Integer anzahl) {
        Daten d = daten(turnierId, anzahl);
        Turnier t = turniere.findById(turnierId).orElseThrow();
        String land = d.international() ? "Nation" : "Landesverband";
        String unter = "Ländervergleich, " + t.runde().name() + (t.getDatum() == null ? "" : ", " + DateTimeFormatter.ofPattern("dd.MM.yyyy").format(t.getDatum()));
        return PdfDokument.erzeuge(new PdfDokument.Kopf(t.getGesamttitel(), unter, logos.bytes(turnierId), LocalDateTime.now()), pdf -> {
            if (d.klassen().isEmpty()) pdf.absatz("Es gibt noch keine Ergebnisse, die zählen.");
            for (Klasse k : d.klassen()) {
                List<PdfTabelle.Spalte> spalten = new ArrayList<>(List.of(zahl("Platz", 6), text(land, 36), zahl("Schützen", 10), zahl("gewertet", 10),
                        zahl("Ringe", 9), zahl(d.zaehler1(), 7), zahl(d.zaehler2(), 7)));
                if (d.zaehler3() != null) spalten.add(zahl(d.zaehler3(), 7));
                PdfTabelle tab = new PdfTabelle(k.name() + ", " + zaehlt(k.gezaehlt()), spalten.toArray(PdfTabelle.Spalte[]::new));
                for (Zeile z : k.zeilen()) {
                    List<Object> w = new ArrayList<>(java.util.Arrays.asList(z.platz(), z.name(), z.schuetzen(), z.gewertet(), z.ringe(), z.zaehler1(), z.zaehler2()));
                    if (d.zaehler3() != null) w.add(z.zaehler3());
                    tab.zeile(w.toArray());
                }
                pdf.tabelle(tab);
            }
            pdf.hinweis("Ohne Platz bleibt, wer weniger Schützen hat, als zählen. Bei gleicher Summe entscheiden " + d.zaehler1() + " und " + d.zaehler2() + ", danach wird der Platz geteilt.");
            if (!d.ohneVerband().isEmpty()) pdf.hinweis("Nicht gezählt, " + land + " fehlt: " + String.join(", ", d.ohneVerband()) + ".");
        });
    }

    private static String zaehlt(Integer n) {
        return n == null ? "alle Schützen zählen" : n == 1 ? "der beste Schütze zählt" : "die besten " + n + " zählen";
    }
}
