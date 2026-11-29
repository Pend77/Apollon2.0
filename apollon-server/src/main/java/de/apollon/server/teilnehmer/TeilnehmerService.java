package de.apollon.server.teilnehmer;

import de.apollon.domain.klassen.Dubletten;
import de.apollon.domain.klassen.Klassenermittlung;
import de.apollon.domain.klassen.Klassenschluessel;
import de.apollon.domain.klassen.Klassenwahl;
import de.apollon.domain.model.Bogenart;
import de.apollon.domain.model.Geschlecht;
import de.apollon.server.stamm.Schuetze;
import de.apollon.server.stamm.SchuetzeRepository;
import de.apollon.server.stamm.Verein;
import de.apollon.server.stamm.VereinRepository;
import de.apollon.server.turnier.Klasse;
import de.apollon.server.turnier.Turnier;
import de.apollon.server.turnier.TurnierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Wizard 2 "Teilnehmer erfassen". */
@Service
@Transactional
public class TeilnehmerService {

    /** Angaben zu einem Teilnehmer, aus der Eingabe, dem Stamm oder einer Importzeile. */
    public record Angaben(String vorname, String nachname, String verein, Bogenart bogen, Geschlecht geschlecht,
                          LocalDate geburtsdatum, String passnummer, Integer klasseNummer, Integer durchgang,
                          Long schuetzeId, de.apollon.domain.planung.Wettkampfvorgabe.Auflage auflage) {
        public Angaben(String vorname, String nachname, String verein, Bogenart bogen, Geschlecht geschlecht,
                       LocalDate geburtsdatum, String passnummer, Integer klasseNummer, Integer durchgang, Long schuetzeId) {
            this(vorname, nachname, verein, bogen, geschlecht, geburtsdatum, passnummer, klasseNummer, durchgang, schuetzeId, null);
        }
    }

    /** auflagen: wählbare Auflagen der vorgeschlagenen Klasse, erste ist der Vorschlag. */
    public record Klassenvorschlag(Integer klasseNummer, String klasseName, String ermittelt, String hinweis,
                                   List<de.apollon.domain.planung.Wettkampfvorgabe.Auflage> auflagen) {
        Klassenvorschlag(Integer klasseNummer, String klasseName, String ermittelt, String hinweis) {
            this(klasseNummer, klasseName, ermittelt, hinweis, List.of());
        }
    }

    /** Wird geworfen, wenn der Schütze schon gemeldet zu sein scheint. Die Oberfläche fragt "Trotzdem anlegen?". */
    public static class MoeglicheDublette extends RuntimeException {
        public MoeglicheDublette(String meldung) {
            super(meldung);
        }
    }

    private final TurnierRepository turniere;
    private final TeilnehmerRepository teilnehmer;
    private final MannschaftRepository mannschaften;
    private final SchuetzeRepository schuetzen;
    private final VereinRepository vereine;

    public TeilnehmerService(TurnierRepository turniere, TeilnehmerRepository teilnehmer,
                             MannschaftRepository mannschaften, SchuetzeRepository schuetzen, VereinRepository vereine) {
        this.turniere = turniere;
        this.teilnehmer = teilnehmer;
        this.mannschaften = mannschaften;
        this.schuetzen = schuetzen;
        this.vereine = vereine;
    }

    public Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }

    @Transactional(readOnly = true)
    public Klassenvorschlag klassenvorschlag(long turnierId, Bogenart bogen, Geschlecht geschlecht, LocalDate geburtsdatum) {
        return klassenvorschlag(turnier(turnierId), bogen, geschlecht, geburtsdatum);
    }

    Klassenvorschlag klassenvorschlag(Turnier t, Bogenart bogen, Geschlecht geschlecht, LocalDate geburtsdatum) {
        if (bogen == null || geschlecht == null) return new Klassenvorschlag(null, null, null, null);
        Klassenschluessel ermittelt = Klassenermittlung.standard().ermittle(bogen, geschlecht, geburtsdatum, t.getDatum());
        Set<Klassenschluessel> angeboten = t.getKlassen().stream().map(Klasse::schluessel).collect(Collectors.toSet());
        Klassenwahl.Vorschlag v = Klassenwahl.vorschlag(ermittelt, geschlecht, angeboten);
        String hinweis = null;
        if (geburtsdatum == null) {
            hinweis = "Ohne Geburtsdatum wird die Herren- bzw. Damenklasse angenommen.";
        }
        if (v.klasse().isEmpty()) {
            return new Klassenvorschlag(null, null, ermittelt.bezeichnung(),
                    "Die Klasse " + ermittelt.bezeichnung() + " wird nicht angeboten und es gibt keine passende höhere.");
        }
        Klasse k = t.klasse(v.klasse().get()).orElseThrow();
        if (v.ausgewichen()) {
            hinweis = "Die Klasse " + ermittelt.bezeichnung() + " wird nicht angeboten. Vorschlag: " + k.getName() + ".";
        }
        return new Klassenvorschlag(k.getNummer(), k.getName(), ermittelt.bezeichnung(), hinweis, Auflagen.wahl(t, k));
    }

    public Teilnehmer anlegen(long turnierId, Angaben a, boolean trotzDublette) {
        Turnier t = turnier(turnierId);
        Schuetze s = schuetzeFinden(a);
        pruefePflicht(t, a, s);
        schuetzeAktualisieren(s, a);
        Klasse k = klasseWaehlen(t, a, s);
        if (!trotzDublette) pruefeDublette(t, s, k, null);
        Teilnehmer neu = new Teilnehmer(t, s, k, durchgang(a.durchgang(), k));
        if (a.auflage() != null) neu.setAuflage(pruefeAuflage(t, k, a.auflage()));
        s.gestartet(k.getBogenart(), t.getDatum());
        if (s.getId() == null) schuetzen.save(s);
        return teilnehmer.save(neu);
    }

    public Teilnehmer aendern(long turnierId, long id, Angaben a, Boolean abmeldungEinzel, Boolean abmeldungMannschaft) {
        Turnier t = turnier(turnierId);
        Teilnehmer tn = laden(turnierId, id);
        Schuetze s = tn.getSchuetze();
        pruefePflicht(t, a, s);
        schuetzeAktualisieren(s, a);
        Klasse alt = tn.getKlasse();
        Klasse neu = a.klasseNummer() == null && a.bogen() == null ? alt : klasseWaehlen(t, a, s);
        pruefeDublette(t, s, neu, tn.getId());
        tn.setKlasse(neu);
        if (!alt.getId().equals(neu.getId())) {
            tn.startplatzLoeschen();
            // Klasse mit festem Durchgang: der Schütze wechselt mit
            if (a.durchgang() == null && neu.getDurchgang() != null) tn.setDurchgang(neu.getDurchgang());
        }
        if (a.durchgang() != null) tn.setDurchgang(a.durchgang());
        if (a.auflage() != null) tn.setAuflage(pruefeAuflage(t, tn.getKlasse(), a.auflage()));
        // Neue Klasse ohne diese Auflage: zurück auf den Vorschlag
        if (tn.getAuflage() != null && !Auflagen.wahl(tn).contains(tn.getAuflage())) tn.setAuflage(null);
        tn.setAbmeldung(abmeldungEinzel != null ? abmeldungEinzel : tn.isAbmeldungEinzel(),
                abmeldungMannschaft != null ? abmeldungMannschaft : tn.isAbmeldungMannschaft());
        return tn;
    }

    /** Löscht den Teilnehmer mit seinen Ergebnissen. Der Schütze bleibt im Stamm. */
    public void loeschen(long turnierId, long id) {
        Teilnehmer tn = laden(turnierId, id);
        for (Mannschaft m : mannschaften.mitMitglied(id)) m.mitgliedEntfernen(tn);
        teilnehmer.delete(tn);
    }

    public record ImportZeile(int zeile, String name, String klasse, String status, String meldung) {
    }

    /**
     * CSV importieren. Mit nurPruefen wird alles durchgespielt und am Ende verworfen,
     * so sieht der Benutzer vorher, was passiert. Dubletten werden übersprungen.
     */
    public List<ImportZeile> importieren(long turnierId, String text, boolean nurPruefen) {
        List<ImportZeile> out = new ArrayList<>();
        for (TeilnehmerImport.Zeile z : TeilnehmerImport.lies(text)) {
            if (z.fehler() != null) {
                out.add(new ImportZeile(z.nummer(), null, null, "FEHLER", z.fehler()));
                continue;
            }
            Angaben a = z.angaben();
            String name = (a.vorname() == null ? "" : a.vorname()) + " " + (a.nachname() == null ? "" : a.nachname());
            try {
                Teilnehmer tn = anlegen(turnierId, a, false);
                out.add(new ImportZeile(z.nummer(), name.trim(), tn.getKlasse().getName(), "OK", null));
            } catch (MoeglicheDublette e) {
                out.add(new ImportZeile(z.nummer(), name.trim(), null, "DUBLETTE", e.getMessage()));
            } catch (IllegalArgumentException e) {
                out.add(new ImportZeile(z.nummer(), name.trim(), null, "FEHLER", e.getMessage()));
            }
        }
        if (nurPruefen) {
            org.springframework.transaction.interceptor.TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        }
        return out;
    }

    public Teilnehmer laden(long turnierId, long id) {
        return teilnehmer.findByIdAndTurnierId(id, turnierId)
                .orElseThrow(() -> new IllegalArgumentException("Diesen Teilnehmer gibt es nicht."));
    }

    /** Hinweise, die in der Teilnehmerliste neben dem Namen stehen. */
    public List<String> hinweise(Teilnehmer tn) {
        List<String> h = new ArrayList<>();
        Schuetze s = tn.getSchuetze();
        Turnier t = tn.getTurnier();
        if (s.getGeburtsdatum() != null) {
            int alter = Klassenermittlung.alterImSportjahr(s.getGeburtsdatum(), t.getDatum());
            if (!Klassenermittlung.alterPasstZuKlasse(alter, tn.getKlasse().getAltersklasse())
                    && !jungerInAeltererKlasse(alter, tn.getKlasse())) {
                h.add("Das Alter passt nicht zur Klasse " + tn.getKlasse().getName() + ".");
            }
        } else if (t.isMeisterschaft()) {
            h.add("Geburtsdatum fehlt.");
        }
        if (s.getVerein() == null) h.add("Verein fehlt.");
        Integer soll = tn.getKlasse().getDurchgang();
        if (soll != null && soll != tn.getDurchgang()) {
            h.add("Die Klasse " + tn.getKlasse().getName() + " schießt in der " + soll + ". Startgruppe.");
        }
        if (tn.isAbmeldungEinzel()) h.add("Abgemeldet.");
        return h;
    }

    /** Jüngere dürfen in einer älteren Klasse starten, das ist kein Fehler. */
    private static boolean jungerInAeltererKlasse(int alter, Klasse k) {
        return alter < k.getAltersklasse().vonAlter();
    }

    private Schuetze schuetzeFinden(Angaben a) {
        if (a.schuetzeId() != null) {
            return schuetzen.findById(a.schuetzeId())
                    .orElseThrow(() -> new IllegalArgumentException("Diesen Schützen gibt es im Stamm nicht."));
        }
        Dubletten.Person p = new Dubletten.Person(a.vorname(), a.nachname(), a.geburtsdatum(), a.passnummer());
        Optional<Schuetze> vorhanden = a.passnummer() == null || a.passnummer().isBlank()
                ? Optional.empty()
                : schuetzen.findByPassnummer(a.passnummer().trim()).stream().findFirst();
        if (vorhanden.isEmpty() && a.nachname() != null) {
            vorhanden = schuetzen.findByNachnameIgnoreCase(a.nachname().trim()).stream()
                    .filter(s -> Dubletten.gleich(s.person(), p)).findFirst();
        }
        return vorhanden.orElseGet(() -> new Schuetze(a.vorname(), a.nachname(), a.geschlecht()));
    }

    private void schuetzeAktualisieren(Schuetze s, Angaben a) {
        if (a.vorname() != null || a.nachname() != null || a.geschlecht() != null) {
            s.aendern(a.vorname() != null ? a.vorname() : s.getVorname(),
                    a.nachname() != null ? a.nachname() : s.getNachname(),
                    a.geschlecht() != null ? a.geschlecht() : s.getGeschlecht());
        }
        if (a.geburtsdatum() != null) s.setGeburtsdatum(a.geburtsdatum());
        if (a.passnummer() != null) s.setPassnummer(a.passnummer());
        if (a.verein() != null) s.setVerein(verein(a.verein()));
    }

    /** Bei Meisterschaften wird das Geburtsdatum für die Altersprüfung gebraucht (Funktionslandkarte 3.1). */
    private void pruefePflicht(Turnier t, Angaben a, Schuetze s) {
        if (t.isMeisterschaft() && a.geburtsdatum() == null && s.getGeburtsdatum() == null) {
            throw new IllegalArgumentException("Bei Meisterschaften wird das Geburtsdatum gebraucht.");
        }
        if (a.geburtsdatum() != null && a.geburtsdatum().isAfter(t.getDatum())) {
            throw new IllegalArgumentException("Das Geburtsdatum liegt nach dem Turnier.");
        }
    }

    private static de.apollon.domain.planung.Wettkampfvorgabe.Auflage pruefeAuflage(Turnier t, Klasse k,
                                                                                   de.apollon.domain.planung.Wettkampfvorgabe.Auflage a) {
        List<de.apollon.domain.planung.Wettkampfvorgabe.Auflage> wahl = Auflagen.wahl(t, k);
        if (!wahl.contains(a)) {
            throw new IllegalArgumentException("Die Auflage " + a.kurz() + " ist in der Klasse " + k.getName() + " nicht möglich."
                    + (wahl.size() == 1 ? " Vorgeschrieben ist " + wahl.get(0).kurz() + "." : ""));
        }
        return a;
    }

    /** Durchgang: angegeben, sonst der feste Durchgang der Klasse, sonst der erste. */
    private static int durchgang(Integer angegeben, Klasse k) {
        if (angegeben != null) return angegeben;
        return k.getDurchgang() != null ? k.getDurchgang() : 1;
    }

    /**
     * Dublette heißt: dieselbe Person schon in derselben Klasse. Mit anderem Bogen oder als zweiter Start
     * in einer anderen Klasse darf ein Schütze ohne Rückfrage mehrfach starten.
     */
    private void pruefeDublette(Turnier t, Schuetze s, Klasse k, Long ausser) {
        for (Teilnehmer tn : teilnehmer.alleImTurnier(t.getId())) {
            if (tn.getId().equals(ausser) || !tn.getKlasse().getId().equals(k.getId())) continue;
            boolean gleich = s.getId() != null ? tn.getSchuetze().getId().equals(s.getId())
                    : Dubletten.gleich(tn.getSchuetze().person(), s.person());
            if (gleich) {
                throw new MoeglicheDublette(tn.anzeigename() + " ist in der Klasse " + tn.getKlasse().getName()
                        + " schon gemeldet (" + tn.getDurchgang() + ". Startgruppe).");
            }
        }
    }

    private Klasse klasseWaehlen(Turnier t, Angaben a, Schuetze s) {
        if (a.klasseNummer() != null) return t.klasse(a.klasseNummer());
        Bogenart bogen = a.bogen() != null ? a.bogen() : s.getBogenart();
        if (bogen == null) throw new IllegalArgumentException("Mit welchem Bogen schießt " + s.getVorname() + "?");
        Klassenvorschlag v = klassenvorschlag(t, bogen, s.getGeschlecht(),
                a.geburtsdatum() != null ? a.geburtsdatum() : s.getGeburtsdatum());
        if (v.klasseNummer() == null) throw new IllegalArgumentException(v.hinweis());
        return t.klasse(v.klasseNummer());
    }

    private Verein verein(String name) {
        if (name == null || name.isBlank()) return null;
        return vereine.findFirstByNameIgnoreCase(name.trim()).orElseGet(() -> vereine.save(new Verein(name)));
    }
}
