package de.apollon.server.ergebnis;

import de.apollon.domain.finale.Teamfinale;
import de.apollon.domain.finale.Wettbewerb;
import de.apollon.domain.mannschaft.Mannschaftsergebnis;
import de.apollon.domain.mannschaft.Mannschaftsregel;
import de.apollon.domain.mannschaft.Mannschaftswertung;
import de.apollon.domain.model.Altersklasse;
import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.wertung.Platzierung;
import de.apollon.domain.wertung.Rangliste;
import de.apollon.domain.wertung.Wertungseintrag;
import de.apollon.server.teilnehmer.Mannschaft;
import de.apollon.server.teilnehmer.MannschaftRepository;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Mannschaftsergebnisse für Mannschafts- und Mixed-Finale (06_Umsetzung_Review Aufgabe 7, docs/02_Wizards.md W7).
 * Gemeinsame Quelle für Wizard 6 (Gleichstände), Wizard 7 (Setzliste) und die Ergebnisliste.
 */
@Service
@Transactional(readOnly = true)
public class Teamauswertung {

    /**
     * Ein Team mit seinem Ergebnis.
     *
     * @param summe    null, wenn das Team geplatzt ist oder noch Ergebnisse fehlen
     * @param gewertet Zahl der gewerteten Schützen, 0 ohne Summe
     * @param finalfaehig genau so viele Gewertete, wie das Regelwerk im Finale verlangt, und passende Bögen
     */
    public record Team(Mannschaft mannschaft, Ergebnis summe, int gewertet, boolean finalfaehig) {
        public String id() {
            return String.valueOf(mannschaft.getId());
        }
    }

    /**
     * Ein Mannschafts- oder Mixed-Wettbewerb.
     *
     * @param klasse  bei Mannschaft die Klasse, beim Mixed die Klasse der Männer (Anker für Finalbaum und Auslosung)
     * @param fehlend Mitglieder, deren Ergebnis noch fehlt
     */
    public record Wettkampf(Wettbewerb wettbewerb, Klasse klasse, String name, List<Team> teams, int fehlend) {
        public boolean vollstaendig() {
            return fehlend == 0 && !teams.isEmpty();
        }

        public List<Team> gewertet() {
            return teams.stream().filter(x -> x.summe() != null).toList();
        }

        /** Teams, die am Finale teilnehmen dürfen (SpO 6.5.3.3, {@link Teamfinale#finalfaehig}). */
        public List<Team> finalfaehig() {
            return gewertet().stream().filter(Team::finalfaehig).toList();
        }

        /** Gewertete Teams, die nicht finalfähig sind, z. B. Zweiermannschaften der freien Regel. */
        public int nichtFinalfaehig() {
            return gewertet().size() - finalfaehig().size();
        }
    }

    private final MannschaftRepository mannschaften;

    public Teamauswertung(MannschaftRepository mannschaften) {
        this.mannschaften = mannschaften;
    }

    /** true, wenn im Turnier Mannschafts- und Mixed-Finale geschossen werden (SpO 6.5.3.3: nur im Freien). */
    public static boolean aktiv(Turnier t) {
        return t.isFinale() && t.isMannschaften() && t.regeln().finale(t.runde(), Wettbewerb.MANNSCHAFT).isPresent();
    }

    /** Alle Wettbewerbe des Turniers: je Klasse mit gemeldeten Mannschaften, je Mixed-Anker mit gebildeten Teams. */
    public List<Wettkampf> wettkaempfe(Turnier t, Map<Long, Auswertung.Stand> staende) {
        if (!aktiv(t)) return List.of();
        List<Wettkampf> out = new ArrayList<>();
        Map<Klasse, List<Mannschaft>> teams = new LinkedHashMap<>();
        t.getKlassen().forEach(k -> teams.put(k, new ArrayList<>()));
        mannschaften.alleImTurnier(t.getId()).stream().filter(m -> !m.isAutomatisch())
                .forEach(m -> teams.computeIfAbsent(m.getKlasse(), k -> new ArrayList<>()).add(m));
        teams.forEach((k, liste) -> {
            if (!liste.isEmpty()) out.add(wettkampf(t, Wettbewerb.MANNSCHAFT, k, name(k, Wettbewerb.MANNSCHAFT), liste, staende));
        });
        Map<Klasse, List<Mannschaft>> mixed = new LinkedHashMap<>();
        mannschaften.mixedImTurnier(t.getId()).forEach(m -> mixed.computeIfAbsent(m.getKlasse(), k -> new ArrayList<>()).add(m));
        mixed.forEach((k, liste) -> out.add(wettkampf(t, Wettbewerb.MIXED, k, name(k, Wettbewerb.MIXED), liste, staende)));
        return out;
    }

    public Optional<Wettkampf> wettkampf(Turnier t, Klasse k, Wettbewerb w, Map<Long, Auswertung.Stand> staende) {
        return wettkaempfe(t, staende).stream()
                .filter(x -> x.wettbewerb() == w && x.klasse().getId().equals(k.getId())).findFirst();
    }

    /** Name eines Finales, überall gleich: „Recurve Herren“, „Recurve Herren Mannschaft“, „Recurve Mixed“ (13 B11). */
    public static String name(Klasse k, Wettbewerb w) {
        return switch (w) {
            case MANNSCHAFT -> k.getTurnier().mannschaftsname(k) + " Mannschaft";
            case MIXED -> mixedName(k);
            case GESAMT -> "Finale aller Bogenklassen";
            default -> k.getName();
        };
    }

    /** "Recurve Mixed", bei Jugendlichen und Älteren mit Altersklasse, z. B. "Recurve Junioren Mixed". */
    public static String mixedName(Klasse maenner) {
        var regeln = maenner.getTurnier().regeln();
        var k = maenner.kennung();
        var ag = regeln.altersgruppe(k.altersgruppe());
        boolean allgemein = ag.equals(regeln.altersgruppen().get(0));
        return regeln.bogenklasse(k.bogenklasse()).name()
                + (allgemein ? "" : " " + ag.name(de.apollon.domain.model.Geschlecht.MAENNLICH)) + " Mixed";
    }

    private Wettkampf wettkampf(Turnier t, Wettbewerb w, Klasse k, String name, List<Mannschaft> liste,
                                Map<Long, Auswertung.Stand> staende) {
        List<Team> teams = new ArrayList<>();
        int fehlend = 0;
        for (Mannschaft m : liste) {
            List<Teilnehmer> mitglieder = m.getMitglieder().stream()
                    .filter(x -> !x.isAbmeldungMannschaft() && staende.containsKey(x.getId())).toList();
            fehlend += (int) mitglieder.stream().filter(x -> !staende.get(x.getId()).vollstaendig()).count();
            Mannschaftsergebnis e = ergebnis(t, w, mitglieder, staende);
            teams.add(e == null || e.geplatzt() ? new Team(m, null, 0, false)
                    : new Team(m, e.summe(), e.gewertet().size(), finalfaehig(t, w, mitglieder, e.gewertet().size())));
        }
        return new Wettkampf(w, k, name, teams, fehlend);
    }

    private static boolean finalfaehig(Turnier t, Wettbewerb w, List<Teilnehmer> mitglieder, int gewertet) {
        if (gewertet != t.regeln().teamgroesse(t.runde(), w)) return false;
        return w != Wettbewerb.MANNSCHAFT
                || t.regeln().pruefeMannschaft(t.runde(), mitglieder.stream().map(x -> x.getKlasse().kennung()).toList()).isEmpty();
    }

    /** Größe des Finalfelds nach Zahl der finalfähigen Teams und Obergrenze des Regelwerks. */
    public static int groesse(Turnier t, Wettbewerb w, int teams) {
        return Teamfinale.groesse(teams, hoechstens(t, w));
    }

    public static int hoechstens(Turnier t, Wettbewerb w) {
        return t.regeln().finale(t.runde(), w).map(f -> f.vorschlag()).orElse(Teamfinale.HOECHSTENS);
    }

    /**
     * Mannschaft: Wertung nach der Regel des Turniers (SpO 0.7.2.2 oder frei). Mixed: Frau und Mann zählen beide
     * (SpO 6.5.3.3.2).
     */
    private static Mannschaftsergebnis ergebnis(Turnier t, Wettbewerb w, List<Teilnehmer> mitglieder, Map<Long, Auswertung.Stand> staende) {
        Mannschaftsregel regel = w == Wettbewerb.MIXED ? Mannschaftsregel.MIXED : t.mannschaftsregel();
        if (mitglieder.size() < regel.minSchuetzen() || mitglieder.size() > regel.maxSchuetzen()) return null;
        return Mannschaftswertung.werte(mitglieder.stream().map(x -> {
            Auswertung.Stand s = staende.get(x.getId());
            return new Mannschaftswertung.Mitglied(String.valueOf(x.getId()), s.vollstaendig() ? s.summe() : null);
        }).toList(), regel, t.gleichstand());
    }

    /** Stechen oder Los wurden für eine andere Summe gesetzt als die aktuelle (06_Umsetzung_Review Aufgabe 4). */
    public static boolean ueberholt(Wettkampf w) {
        return w.teams().stream().anyMatch(x -> x.mannschaft().gleichstandUeberholt(x.summe()));
    }

    /** Wertungseinträge der finalfähigen Teams für Setzliste, Stechen und Los. */
    public static List<Wertungseintrag> eintraege(Wettkampf w, boolean ohneEntscheidung) {
        return w.finalfaehig().stream().map(x -> new Wertungseintrag(x.id(), x.summe(),
                ohneEntscheidung ? 0 : x.mannschaft().getStechen(), ohneEntscheidung ? 0 : x.mannschaft().getLos())).toList();
    }

    /** Rangliste der gewerteten Teams mit Setzposition für die Finaltabelle. */
    public static List<Platzierung> rangliste(Turnier t, Wettkampf w, boolean ohneEntscheidung) {
        return Rangliste.berechne(t.gleichstand(), eintraege(w, ohneEntscheidung));
    }
}
