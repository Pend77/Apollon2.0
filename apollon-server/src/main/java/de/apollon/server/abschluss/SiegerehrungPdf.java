package de.apollon.server.abschluss;

import de.apollon.server.pdf.PdfDokument;
import de.apollon.server.pdf.PdfSchrift;
import de.apollon.server.pdf.PdfTabelle;
import org.openpdf.text.Phrase;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** Liste zum Vorlesen bei der Siegerehrung (14 M10), der Sieger jeder Klasse zuletzt. */
@Service
@Transactional(readOnly = true)
public class SiegerehrungPdf {

    static final String FINALE_OFFEN = "Das Finale ist nicht zu Ende geschossen. Es gelten die Plätze der Qualifikation.";

    private final ErgebnisService ergebnisse;
    private final de.apollon.server.logo.LogoService logos;

    public SiegerehrungPdf(ErgebnisService ergebnisse, de.apollon.server.logo.LogoService logos) {
        this.ergebnisse = ergebnisse;
        this.logos = logos;
    }

    /** @param bis bis zu welchem Platz geehrt wird, null = 3 */
    public byte[] erzeuge(long turnierId, Integer bis) {
        int n = bis == null ? 3 : Math.max(1, bis);
        ErgebnisService.Ergebnisse e = ergebnisse.ergebnisse(turnierId, null);
        PdfDokument.Kopf kopf = new PdfDokument.Kopf("Siegerehrung bis Platz " + n, e.gesamttitel() + ", "
                + DateTimeFormatter.ofPattern("dd.MM.yyyy").format(e.datum()), logos.bytes(turnierId), LocalDateTime.now());
        return PdfDokument.erzeuge(kopf, pdf -> {
            boolean leer = true;
            for (ErgebnisService.KlassenListe k : e.klassen()) {
                List<ErgebnisService.Zeile> geehrt = new ArrayList<>(k.zeilen().stream().filter(z -> z.platz() != null && z.platz() <= n).toList());
                if (geehrt.isEmpty()) continue;
                leer = false;
                java.util.Collections.reverse(geehrt);
                PdfTabelle tab = tabelle(k.name());
                for (ErgebnisService.Zeile z : geehrt) {
                    tab.zeile(gross(z.platz() + ".", true), gross(z.vorname() + " " + z.nachname(), true), gross(z.verein(), false),
                            gross(z.ausFinale() ? "Finale" : z.ringe() + " Ringe", false));
                }
                pdf.zusammen(tab);
                if (k.finaleOffen()) pdf.hinweis(FINALE_OFFEN);
                if (k.ohneTitel() != null) pdf.hinweis(k.ohneTitel());
            }
            for (ErgebnisService.MannschaftListe m : e.mannschaften()) {
                // Beim DFBV wird erst ab zwei Mannschaften geehrt (8.2.2)
                List<ErgebnisService.MannschaftZeile> geehrt = m.ohneEhrung() != null ? List.of()
                        : new ArrayList<>(m.zeilen().stream().filter(z -> z.platz() != null && z.platz() <= n).toList());
                if (geehrt.isEmpty()) continue;
                leer = false;
                java.util.Collections.reverse(geehrt);
                PdfTabelle tab = tabelle((e.nurMannschaften() ? "" : "Mannschaft ") + m.titel());
                for (ErgebnisService.MannschaftZeile z : geehrt) {
                    Phrase team = gross(z.name(), true);
                    if (z.vereinszusatz() != null) team.addAll(gross("\n" + z.vereinszusatz(), false).getChunks());
                    tab.zeile(gross(z.platz() + ".", true), team,
                            gross(z.mitglieder().stream().map(ErgebnisService.Mitglied::name).collect(Collectors.joining(", ")), false),
                            gross(z.punkte() != null ? z.punkte() + " Punkte" : z.ringe() + " Ringe", false));
                }
                pdf.zusammen(tab);
                if (m.finaleOffen()) pdf.hinweis(FINALE_OFFEN);
            }
            if (leer) pdf.absatz("Es gibt noch keine vollständigen Ergebnisse.");
        });
    }

    public String dateiname(long turnierId) {
        return de.apollon.server.druck.Dateiname.sauber("Siegerehrung " + ergebnisse.ergebnisse(turnierId, null).turnier()) + ".pdf";
    }

    private static PdfTabelle tabelle(String titel) {
        return new PdfTabelle(titel, PdfTabelle.text("Platz", 7), PdfTabelle.text("Name", 32), PdfTabelle.text("", 40), PdfTabelle.zahl("", 14));
    }

    private static Phrase gross(String s, boolean fett) {
        return new Phrase(s == null ? "" : s, fett ? PdfSchrift.fett(12) : PdfSchrift.normal(11));
    }
}
