package de.apollon.server.altdaten;

import de.apollon.domain.altdaten.Altabgleich;
import de.apollon.domain.altdaten.Altabgleich.Treffer;
import de.apollon.domain.altdaten.Altbestand;
import de.apollon.domain.altdaten.Altmeldung;
import de.apollon.domain.altdaten.Altmeldung.Bereich;
import de.apollon.domain.altdaten.Altperson;
import de.apollon.domain.altdaten.Altzeile;
import de.apollon.domain.klassen.Dubletten;
import de.apollon.server.stamm.Schuetze;
import de.apollon.server.stamm.Verein;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Vergleicht Vereine und Schützen der alten Datei mit dem Stamm (14 M15). Vorschau und Übernahme rechnen mit demselben
 * Abgleich. Was schon im Stamm steht, wird nie geändert, der Bericht nennt Unterschiede.
 */
final class AltAbgleich {

    /** @param stamm null = neu */
    static final class VereinFund {
        final String name;
        String nummer;
        String verband;
        Verein stamm;

        VereinFund(String name, String nummer, String verband) {
            this.name = name;
            this.nummer = nummer;
            this.verband = verband;
        }
    }

    static final class PersonFund {
        Altperson person;
        Schuetze stamm;
        /** Kandidat, bei dem das Büro entscheidet, ob es dieselbe Person ist. */
        Schuetze frage;

        PersonFund(Altperson person) {
            this.person = person;
        }

        /** Bleibt zwischen Vorschau und Übernahme gleich. */
        String schluessel() {
            return person.name() + "|" + person.verein() + "|" + person.geburtsdatum() + "|" + person.passnummer();
        }
    }

    final Map<String, VereinFund> vereine = new LinkedHashMap<>();
    final List<PersonFund> personen = new ArrayList<>();
    private final Map<Altperson, PersonFund> jeAngabe = new HashMap<>();
    private final List<Altmeldung> meldungen;

    AltAbgleich(Altbestand b, List<Altperson> alle, List<Verein> vereinsstamm, List<Schuetze> schuetzenstamm,
                Set<String> verbaende, Set<String> neuePersonen, List<Altmeldung> meldungen) {
        this.meldungen = meldungen;
        for (Altzeile z : b.tabelle("VerNr")) verein(z.text("VereinV"), z.nummer("VereinsNrV"), null);
        TreeSet<String> unbekannt = new TreeSet<>();
        for (Altperson p : alle) {
            String lv = p.verband() == null ? null : p.verband().toUpperCase(java.util.Locale.ROOT);
            if (lv != null && !verbaende.contains(lv)) {
                unbekannt.add(lv);
                lv = null;
            }
            verein(p.verein(), p.vereinsnummer(), lv);
        }
        if (!unbekannt.isEmpty()) {
            hinweis(Bereich.VEREINE, "Diese Kürzel sind keine Landesverbände des DSB und bleiben leer: " + String.join(", ", unbekannt) + ".");
        }
        vereineAbgleichen(vereinsstamm);
        zusammenlegen(alle);
        personenAbgleichen(schuetzenstamm, neuePersonen);
    }

    VereinFund verein(Altperson p) {
        return p.verein() == null ? null : vereine.get(Dubletten.verein(p.verein()));
    }

    PersonFund person(Altperson p) {
        return jeAngabe.get(p);
    }

    private void verein(String name, String nummer, String verband) {
        if (name == null || Dubletten.verein(name).isEmpty()) return;
        VereinFund f = vereine.computeIfAbsent(Dubletten.verein(name), k -> new VereinFund(name, nummer, verband));
        f.nummer = gleichOderErstes(f.nummer, nummer, name, "Vereinsnummern");
        f.verband = gleichOderErstes(f.verband, verband, name, "Landesverbände");
    }

    private String gleichOderErstes(String da, String neu, String name, String was) {
        if (da == null) return neu;
        if (neu != null && !da.equalsIgnoreCase(neu)) {
            hinweis(Bereich.VEREINE, name + ": In der Datei stehen verschiedene " + was + " (" + da + " und " + neu + "). Es gilt " + da + ".");
        }
        return da;
    }

    private void vereineAbgleichen(List<Verein> stamm) {
        Map<String, Verein> nachName = new HashMap<>();
        Map<String, Verein> nachNummer = new HashMap<>();
        for (Verein v : stamm) {
            nachName.putIfAbsent(Dubletten.verein(v.getName()), v);
            // Vereinsnummern vergibt jeder Landesverband selbst, allein sind sie nicht eindeutig
            if (v.getVereinsnummer() != null && v.getLandesverband() != null) {
                nachNummer.putIfAbsent(v.getLandesverband() + "|" + v.getVereinsnummer(), v);
            }
        }
        vereine.forEach((schluessel, f) -> {
            f.stamm = f.nummer == null || f.verband == null ? null : nachNummer.get(f.verband + "|" + f.nummer);
            if (f.stamm != null && !Dubletten.verein(f.stamm.getName()).equals(schluessel)) {
                hinweis(Bereich.VEREINE, f.name + ": Die Vereinsnummer " + f.nummer + " gehört im Stamm zu „" + f.stamm.getName() + "“. Es gilt der Verein im Stamm.");
            }
            if (f.stamm == null) f.stamm = nachName.get(schluessel);
            if (f.stamm != null) {
                unterschied(Bereich.VEREINE, f.name, "Vereinsnummer", f.nummer, f.stamm.getVereinsnummer());
                unterschied(Bereich.VEREINE, f.name, "Landesverband", f.verband, f.stamm.getLandesverband());
            }
        });
    }

    /** Dieselbe Person kann in der Namenstabelle und in mehreren Startgruppen stehen. */
    private void zusammenlegen(List<Altperson> alle) {
        Map<String, List<PersonFund>> nachName = new HashMap<>();
        for (Altperson p : alle) {
            if (jeAngabe.containsKey(p)) continue;
            List<PersonFund> gleicheNamen = nachName.computeIfAbsent(Dubletten.name(p.vorname(), p.nachname()), k -> new ArrayList<>());
            PersonFund f = gleicheNamen.stream().filter(x -> Altabgleich.person(x.person, p) == Treffer.GLEICH).findFirst()
                    .or(() -> gleicheNamen.stream().filter(x -> Altabgleich.person(x.person, p) == Treffer.VIELLEICHT).findFirst())
                    .orElse(null);
            if (f == null) {
                f = new PersonFund(p);
                personen.add(f);
                gleicheNamen.add(f);
            } else {
                f.person = Altabgleich.zusammen(f.person, p);
            }
            jeAngabe.put(p, f);
        }
    }

    private void personenAbgleichen(List<Schuetze> stamm, Set<String> neuePersonen) {
        Map<String, List<Schuetze>> nachName = new HashMap<>();
        Map<String, Schuetze> nachPass = new HashMap<>();
        for (Schuetze s : stamm) {
            if (s.isGeloescht()) continue;
            nachName.computeIfAbsent(Dubletten.name(s.getVorname(), s.getNachname()), k -> new ArrayList<>()).add(s);
            if (s.getPassnummer() != null) nachPass.putIfAbsent(s.getPassnummer().toLowerCase(java.util.Locale.ROOT), s);
        }
        for (PersonFund f : personen) {
            Altperson p = f.person;
            List<Schuetze> kandidaten = nachName.getOrDefault(Dubletten.name(p.vorname(), p.nachname()), List.of());
            f.stamm = erster(kandidaten, p, Treffer.GLEICH);
            if (f.stamm == null) {
                f.frage = erster(kandidaten, p, Treffer.VIELLEICHT);
                if (f.frage != null && !neuePersonen.contains(f.schluessel())) f.stamm = f.frage;
            }
            if (f.stamm != null) {
                if (p.geburtsdatum() != null && f.stamm.getGeburtsdatum() == null) hinweis(Bereich.SCHUETZEN, p.name() + ": Das Geburtsdatum aus der Datei fehlt im Stamm. Es wird nicht geändert.");
                if (p.passnummer() != null && f.stamm.getPassnummer() == null) hinweis(Bereich.SCHUETZEN, p.name() + ": Die Passnummer aus der Datei fehlt im Stamm. Es wird nicht geändert.");
                unterschied(Bereich.SCHUETZEN, p.name(), "Passnummer", p.passnummer(), f.stamm.getPassnummer());
                VereinFund v = verein(p);
                if (v != null && (f.stamm.getVerein() == null || v.stamm == null || !v.stamm.getId().equals(f.stamm.getVerein().getId()))) {
                    hinweis(Bereich.SCHUETZEN, p.name() + ": In der Datei steht der Verein „" + p.verein() + "“, im Stamm " + (f.stamm.getVerein() == null ? "keiner" : "„" + f.stamm.vereinsname() + "“") + ". Es gilt der Stamm.");
                }
                continue;
            }
            if (f.frage == null && !kandidaten.isEmpty()) {
                hinweis(Bereich.SCHUETZEN, p.name() + " (" + (p.verein() == null ? "ohne Verein" : p.verein()) + "): Der Name steht schon im Stamm, aber mit anderem Verein, Geburtsdatum oder Pass. Kommt als neuer Schütze, zusammenführen geht auf der Seite Schützen.");
            }
            Schuetze pass = p.passnummer() == null ? null : nachPass.get(p.passnummer().toLowerCase(java.util.Locale.ROOT));
            if (pass != null) {
                hinweis(Bereich.SCHUETZEN, p.name() + ": Die Passnummer gehört im Stamm zu " + pass.getNachname() + ", " + pass.getVorname() + ". Bitte prüfen.");
            }
        }
    }

    private static Schuetze erster(List<Schuetze> kandidaten, Altperson p, Treffer t) {
        return kandidaten.stream().filter(s -> Altabgleich.person(new Altperson(s.getVorname(), s.getNachname(), s.getGeschlecht(),
                s.getBogenart(), s.getGeburtsdatum(), s.getPassnummer(), s.vereinsname(), null, null), p) == t).findFirst().orElse(null);
    }

    private void unterschied(Bereich b, String wer, String was, String datei, String stamm) {
        if (datei != null && stamm != null && !datei.equalsIgnoreCase(stamm)) {
            hinweis(b, wer + ": " + was + " in der Datei " + datei + ", im Stamm " + stamm + ". Es gilt der Stamm.");
        }
    }

    private void hinweis(Bereich b, String text) {
        meldungen.add(Altmeldung.hinweis(b, text));
    }
}
