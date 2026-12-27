package de.apollon.server.teilnehmer;

import de.apollon.domain.mannschaft.Mannschaftsregel;
import de.apollon.domain.mannschaft.Mannschaftswertung;
import de.apollon.domain.mannschaft.Mixedbildung;
import de.apollon.domain.finale.Wettbewerb;
import de.apollon.domain.regelwerk.ifaa.IfaaMixedmannschaft;
import de.apollon.domain.model.Geschlecht;
import de.apollon.server.ergebnis.Teamauswertung;
import de.apollon.server.finale.FinalmatchRepository;
import de.apollon.server.turnier.Turnier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Wizard 2 Unterschritt "Mannschaften". */
@Service
@Transactional
public class MannschaftService {

    private final TeilnehmerService teilnehmerService;
    private final MannschaftRepository mannschaften;
    private final de.apollon.server.protokoll.AenderungService protokoll;
    private final FinalmatchRepository finalmatches;

    public MannschaftService(TeilnehmerService teilnehmerService, MannschaftRepository mannschaften,
                             de.apollon.server.protokoll.AenderungService protokoll, FinalmatchRepository finalmatches) {
        this.finalmatches = finalmatches;
        this.teilnehmerService = teilnehmerService;
        this.mannschaften = mannschaften;
        this.protokoll = protokoll;
    }

    /** Nach dem ersten Ergebnis protokolliert (07 A2). */
    public Mannschaft anlegen(long turnierId, String name, List<Long> teilnehmerIds) {
        var vorher = protokoll.bild(turnierId);
        Mannschaft m = anlegenOhneProtokoll(turnierId, name, teilnehmerIds, null);
        mannschaften.flush();
        protokoll.vergleiche(teilnehmerService.turnier(turnierId), vorher);
        return m;
    }

    /**
     * Mannschaft mit neuen Schützen in einem Schritt anmelden (07 H2, 04 Nr. 69). Alle starten in derselben Klasse und
     * Startgruppe, Bogen und Geschlecht kommen aus der Klasse. Geht etwas nicht, wird niemand angelegt.
     */
    public Mannschaft anmelden(long turnierId, String name, String verein, Integer klasseNummer, Integer startgruppe,
                               List<TeilnehmerService.Angaben> schuetzen, boolean trotzDublette) {
        Turnier t = teilnehmerService.turnier(turnierId);
        if (!t.isMannschaften()) throw new IllegalArgumentException("In diesem Turnier gibt es keine Mannschaftswertung.");
        if (verein == null || verein.isBlank()) throw new IllegalArgumentException("Für welchen Verein schießt die Mannschaft?");
        if (klasseNummer == null) throw new IllegalArgumentException("In welcher Klasse schießt die Mannschaft?");
        de.apollon.server.turnier.Klasse k = t.klasse(klasseNummer);
        List<TeilnehmerService.Angaben> liste = schuetzen == null ? List.of() : schuetzen;
        List<String> fehler = Mannschaftswertung.pruefeZusammensetzung(t.mannschaftsregel(),
                liste.stream().map(x -> verein).toList(), liste.stream().map(x -> "").toList());
        if (!fehler.isEmpty()) throw new IllegalArgumentException(String.join(" ", fehler));
        List<Long> ids = liste.stream().map(a -> teilnehmerService.anlegen(turnierId, new TeilnehmerService.Angaben(a.vorname(),
                a.nachname(), verein, k.getBogenklasse(), k.getGeschlecht() == Geschlecht.GEMISCHT ? a.geschlecht() : k.getGeschlecht(),
                a.geburtsdatum(), a.passnummer(), klasseNummer, startgruppe, a.schuetzeId(), a.auflage(), a.nation(),
                a.weitermeldung(), a.vorleistung()), trotzDublette).getId()).toList();
        // Die Schützen hat anlegen() schon protokolliert
        var vorher = protokoll.bild(turnierId);
        Mannschaft m = anlegenOhneProtokoll(turnierId, name == null || name.isBlank() ? freierName(turnierId, verein.trim()) : name, ids, k);
        mannschaften.flush();
        protokoll.vergleiche(t, vorher);
        return m;
    }

    /** „SV A“, für die nächste Mannschaft des Vereins „SV A 2“. */
    private String freierName(long turnierId, String verein) {
        java.util.Set<String> namen = mannschaften.alleImTurnier(turnierId).stream().map(Mannschaft::getName)
                .collect(java.util.stream.Collectors.toSet());
        String frei = verein;
        for (int n = 2; namen.contains(frei); n++) frei = verein + " " + n;
        return frei;
    }

    /** @param gewuenscht Klasse, für die das Büro die Mannschaft ausdrücklich gemeldet hat, null = aus den Schützen */
    private Mannschaft anlegenOhneProtokoll(long turnierId, String name, List<Long> teilnehmerIds,
                                            de.apollon.server.turnier.Klasse gewuenscht) {
        Turnier t = teilnehmerService.turnier(turnierId);
        if (!t.isMannschaften()) throw new IllegalArgumentException("In diesem Turnier gibt es keine Mannschaftswertung.");
        if (teilnehmerIds == null || teilnehmerIds.isEmpty()) {
            throw new IllegalArgumentException("Wer gehört zur Mannschaft?");
        }
        List<Teilnehmer> mitglieder = teilnehmerIds.stream().distinct().map(id -> teilnehmerService.laden(turnierId, id)).toList();
        Mannschaftsregel regel = t.mannschaftsregel();
        // Wer zusammen eine Mannschaft bilden darf, sagt das Regelwerk (DSB dieselbe Klasse, DBSV WKO 1.13)
        List<String> fehler = new java.util.ArrayList<>(Mannschaftswertung.pruefeZusammensetzung(regel,
                mitglieder.stream().map(m -> m.vereinsname()).toList(),
                mitglieder.stream().map(m -> t.mannschaftsgruppe(m.getKlasse())).toList(), t.regeln().mannschaftsgruppeFehler(t.runde())));
        if (regel.gleicheKlasse() && fehler.isEmpty()) {
            fehler.addAll(t.regeln().pruefeMannschaft(t.runde(), mitglieder.stream().map(m -> m.getKlasse().kennung()).toList()));
        }
        for (Teilnehmer m : mitglieder) {
            if (m.isAbmeldungMannschaft()) fehler.add(m.anzeigename() + " ist für die Mannschaft abgemeldet.");
            mannschaften.mitMitglied(m.getId()).stream().filter(x -> !x.isAutomatisch() && x.getArt() == Mannschaft.Art.TEAM).findFirst()
                    .ifPresent(x -> fehler.add(m.anzeigename() + " schießt schon in der Mannschaft " + x.getName() + "."));
        }
        if (!fehler.isEmpty()) throw new IllegalArgumentException(String.join(" ", fehler));
        Teilnehmer erster = mitglieder.get(0);
        return mannschaften.save(new Mannschaft(t, gewuenscht != null ? gewuenscht : anker(t, erster.getKlasse()), name,
                erster.verein(), false, mitglieder));
    }

    /** Gewertet wird je Gruppe. Beim DSB in der Mannschaftsklasse aus W1, sonst in der ersten Klasse der Gruppe. */
    private static de.apollon.server.turnier.Klasse anker(Turnier t, de.apollon.server.turnier.Klasse klasse) {
        if (de.apollon.domain.mannschaft.Klassengruppen.waehlbar(t.getRegelwerk())) return t.mannschaftsklasse(klasse);
        String g = t.mannschaftsgruppe(klasse);
        return t.getKlassen().stream().filter(k -> t.mannschaftsgruppe(k).equals(g))
                .min(java.util.Comparator.comparingInt(de.apollon.server.turnier.Klasse::getNummer)).orElse(klasse);
    }


    /**
     * Mixed-Team von Hand (07 H1): eine Frau und ein Mann desselben Vereins, derselben Bogenart und Altersklasse. Steht
     * jemand schon in einem automatisch gebildeten Team, wird dieses aufgelöst.
     */
    public Mannschaft mixedAnlegen(long turnierId, String name, List<Long> teilnehmerIds) {
        var vorher = protokoll.bild(turnierId);
        Turnier t = teilnehmerService.turnier(turnierId);
        if (!Teamauswertung.aktiv(t)) {
            throw new IllegalArgumentException("Mixed-Finale gibt es hier nicht. Es braucht Finale und Mannschaften, beim DSB nur im Freien.");
        }
        List<Teilnehmer> paar = (teilnehmerIds == null ? List.<Long>of() : teilnehmerIds).stream().distinct()
                .map(id -> teilnehmerService.laden(turnierId, id)).toList();
        List<String> fehler = new java.util.ArrayList<>(Mixedbildung.pruefe(paar.stream().map(x -> new Mixedbildung.Partner(
                x.anzeigename(), x.verein() == null ? null : String.valueOf(x.verein().getId()),
                x.getKlasse().getBogenklasse() + "|" + x.getKlasse().getAltersgruppe(), geschlecht(x) == Geschlecht.WEIBLICH)).toList()));
        for (Teilnehmer x : paar) {
            if (x.isAbmeldungMannschaft()) fehler.add(x.anzeigename() + " ist für die Mannschaft abgemeldet.");
            mannschaften.mitMitglied(x.getId()).stream().filter(m -> m.getArt() == Mannschaft.Art.MIXED && !m.isAutomatisch()).findFirst()
                    .ifPresent(m -> fehler.add(x.anzeigename() + " schießt schon im Mixed-Team " + m.getName() + "."));
        }
        if (!fehler.isEmpty()) throw new IllegalArgumentException(String.join(" ", fehler));
        de.apollon.server.turnier.Klasse eine = paar.get(0).getKlasse();
        // Anker ist die Klasse der Männer, bei gemischten Klassen die Klasse selbst
        de.apollon.server.turnier.Klasse anker = t.getKlassen().stream()
                .filter(k -> k.gleicheGruppe(eine) && k.getGeschlecht() != Geschlecht.WEIBLICH).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Für dieses Team fehlt die Klasse der Männer."));
        setzungVerwerfen(anker, Wettbewerb.MIXED);
        List<Mannschaft> bisher = mannschaften.mixedImTurnier(turnierId);
        List<Mannschaft> weg = bisher.stream().filter(Mannschaft::isAutomatisch)
                .filter(m -> m.getMitglieder().stream().anyMatch(paar::contains)).toList();
        mannschaften.deleteAll(weg);
        mannschaften.flush();
        java.util.Set<String> namen = bisher.stream().filter(m -> !weg.contains(m) && m.getKlasse() == anker).map(Mannschaft::getName)
                .collect(java.util.stream.Collectors.toSet());
        boolean eigener = name != null && !name.isBlank();
        if (eigener && namen.contains(name.trim())) {
            throw new IllegalArgumentException("Ein Mixed-Team mit dem Namen " + name.trim() + " gibt es schon.");
        }
        Mannschaft m = mannschaften.save(Mannschaft.mixed(t, anker, eigener ? name : mixedName(paar.get(0).vereinsname(), anker, namen),
                paar.get(0).verein(), false, paar));
        mannschaften.flush();
        protokoll.vergleiche(t, vorher);
        return m;
    }

    /**
     * Mixed Mannschaft des DFBV (7.1.2): 5 Schützen aus verschiedenen Klassen, auch aus verschiedenen Vereinen. Annahme:
     * Jeder schießt nur in einer, die Sportordnung sagt dazu nichts.
     */
    public Mannschaft fuenferAnlegen(long turnierId, String name, List<Long> teilnehmerIds) {
        Turnier t = teilnehmerService.turnier(turnierId);
        if (!fuenferMoeglich(t)) throw new IllegalArgumentException("Diese Mixed Mannschaft gibt es nur beim DFBV, wenn Mannschaften gewählt sind.");
        List<Teilnehmer> mitglieder = (teilnehmerIds == null ? List.<Long>of() : teilnehmerIds).stream().distinct()
                .map(id -> teilnehmerService.laden(turnierId, id)).toList();
        List<String> fehler = new java.util.ArrayList<>(pruefeFuenfer(mitglieder));
        if (name == null || name.isBlank()) fehler.add("Wie heißt die Mannschaft?");
        List<Mannschaft> bisher = mannschaften.fuenferImTurnier(turnierId);
        if (name != null && bisher.stream().anyMatch(m -> m.getName().equalsIgnoreCase(name.trim()))) {
            fehler.add("Eine Mixed Mannschaft mit dem Namen " + name.trim() + " gibt es schon.");
        }
        for (Teilnehmer x : mitglieder) {
            if (x.isAbmeldungMannschaft()) fehler.add(x.anzeigename() + " ist für die Mannschaft abgemeldet.");
            bisher.stream().filter(m -> m.getMitglieder().stream().anyMatch(y -> y.getId().equals(x.getId()))).findFirst()
                    .ifPresent(m -> fehler.add(x.anzeigename() + " schießt schon in der Mixed Mannschaft " + m.getName() + "."));
        }
        if (!fehler.isEmpty()) throw new IllegalArgumentException(String.join(" ", fehler));
        var vorher = protokoll.bild(turnierId);
        Mannschaft m = mannschaften.save(Mannschaft.fuenfer(t, name, mitglieder));
        mannschaften.flush();
        protokoll.vergleiche(t, vorher);
        return m;
    }

    public static boolean fuenferMoeglich(Turnier t) {
        return t.isMannschaften() && t.regeln().mixedMannschaftZuFuenft();
    }

    /** Zusammensetzung nach DFBV 7.1.2.2 und 7.1.2.3. Leer, wenn alles passt. */
    public static List<String> pruefeFuenfer(List<Teilnehmer> mitglieder) {
        return IfaaMixedmannschaft.pruefe(mitglieder.stream().map(x -> new IfaaMixedmannschaft.Mitglied(
                x.getKlasse().getBogenklasse(), x.getKlasse().getAltersgruppe(), String.valueOf(x.getKlasse().getNummer()))).toList());
    }

    /** „SV A Recurve Mixed“, für ein weiteres Team des Vereins mit Nummer. */
    public static String mixedName(String verein, de.apollon.server.turnier.Klasse anker, java.util.Set<String> vergeben) {
        String name = verein + " " + Teamauswertung.mixedName(anker);
        String frei = name;
        for (int n = 2; vergeben.contains(frei); n++) frei = name + " " + n;
        return frei;
    }

    private static Geschlecht geschlecht(Teilnehmer x) {
        Geschlecht g = x.getKlasse().getGeschlecht();
        return g == Geschlecht.GEMISCHT ? x.getSchuetze().getGeschlecht() : g;
    }

    /** Ein begonnenes Finale hält die Teams fest. Eine Setzliste ohne Ergebnisse wird verworfen, W7 erstellt sie neu. */
    private void setzungVerwerfen(de.apollon.server.turnier.Klasse k, Wettbewerb w) {
        if (finalmatches.begonnen(k.getId(), w)) {
            throw new IllegalArgumentException("Das " + w.bezeichnung() + "-Finale von " + k.getName() + " hat schon begonnen. Die Teams bleiben.");
        }
        finalmatches.deleteAll(finalmatches.derKlasse(k.getId(), w));
        finalmatches.flush();
    }

    public void loeschen(long turnierId, long id) {
        var vorher = protokoll.bild(turnierId);
        Mannschaft m = mannschaften.findByIdAndTurnierId(id, turnierId)
                .orElseThrow(() -> new IllegalArgumentException("Diese Mannschaft gibt es nicht."));
        setzungVerwerfen(m.getKlasse(), m.getArt() == Mannschaft.Art.MIXED ? Wettbewerb.MIXED : Wettbewerb.MANNSCHAFT);
        mannschaften.delete(m);
        mannschaften.flush();
        protokoll.vergleiche(teilnehmerService.turnier(turnierId), vorher);
    }
}
