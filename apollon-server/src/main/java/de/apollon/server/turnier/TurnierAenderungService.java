package de.apollon.server.turnier;

import de.apollon.domain.ablauf.Aenderbarkeit;
import de.apollon.domain.ablauf.Aenderbarkeit.Angabe;
import de.apollon.domain.meldung.Platzverteilung;
import de.apollon.domain.model.Ebene;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.planung.Schiessleitung;
import de.apollon.domain.protokoll.Aenderungsart;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.regelwerk.Wettkampfklasse;
import de.apollon.server.druck.DruckService;
import de.apollon.server.ergebnis.ErgebnisRepository;
import de.apollon.server.finale.Finalmatch;
import de.apollon.server.finale.FinalmatchRepository;
import de.apollon.server.protokoll.AenderungService;
import de.apollon.server.rekord.RekordpruefungService;
import de.apollon.server.teilnehmer.Mannschaft;
import de.apollon.server.teilnehmer.MannschaftRepository;
import de.apollon.server.teilnehmer.Teilnehmer;
import de.apollon.server.teilnehmer.TeilnehmerRepository;
import de.apollon.server.teilnehmer.TeilnehmerService;
import de.apollon.server.vorlage.VorlageService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Ein angelegtes Turnier nachträglich ändern (14 M3). W1 schickt immer den ganzen gewünschten Stand, der Dienst
 * vergleicht und prüft jede abweichende Angabe gegen {@link Aenderbarkeit}. Vorschau und Speichern gehen denselben Weg,
 * die Vorschau verwirft am Ende alles.
 */
@Service
@Transactional
public class TurnierAenderungService {

    /** Gewünschter Stand einer Klasse, Schlüssel wie beim Anlegen. */
    public record KlasseAngabe(String bogenklasse, String altersgruppe, String bogenart, String altersklasse,
                               Geschlecht geschlecht, Integer finalgroesse, Integer durchgang, Integer plaetze,
                               String mannschaftIn) {
        Klassenkennung kennung() {
            String b = bogenklasse != null ? bogenklasse : bogenart;
            String a = altersgruppe != null ? altersgruppe : altersklasse;
            if (b == null || a == null) throw new IllegalArgumentException("Welche Klasse ist gemeint?");
            return new Klassenkennung(b, a, geschlecht);
        }
    }

    public record TerminAngabe(LocalDate datum, LocalTime uhrzeit) {
    }

    /** Aus W1 Schritt 7. Die Limitzahlen ändert nur Station 8. */
    public record Meisterschaftstexte(BigDecimal startgeld, String einladung, String bankverbindung, String startkarte,
                                       BigDecimal startgeldMannschaft) {
    }

    /** @param version zuletzt gelesene Version, damit zwei offene Fenster sich nicht überschreiben */
    public record Wunsch(Integer version, String name, Regelwerk regelwerk, String runde, Turniertyp typ, LocalDate datum,
                         String ort, String veranstalter, Integer durchgaenge, Integer distanzen, List<TerminAngabe> termine,
                         boolean meisterschaft, Ebene ebene, Boolean folgendesSportjahr, boolean finale, boolean rekorde,
                         List<RekordpruefungService.Angabe> rekordebenen, Boolean international, Schiessleitung schiessleitung,
                         Boolean mannschaften, String mannschaftsregel, boolean vereinsmannschaften, Integer scheiben,
                         Integer schuetzenJeScheibe, Boolean plaetzeJeKlasse, Integer mindestzahlKlasse,
                         List<KlasseAngabe> klassen, Meisterschaftstexte meisterschaftsdaten,
                         boolean nurMannschaften, Long logo) {
    }

    /** Was an einer vorhandenen Klasse nicht geht, null = geht. */
    public record KlasseSperre(String bogenklasse, String altersgruppe, Geschlecht geschlecht, String entfernen,
                               String finale, String startgruppe) {
    }

    /**
     * Füllt W1 im Änderungsmodus.
     *
     * @param sperren            Angabe mit Grund, nur was nicht änderbar ist
     * @param letzteStartgruppe  warum sich die letzte Startgruppe nicht entfernen lässt, null = geht
     */
    public record Einstellungen(int version, VorlageService.Vorbelegung vorbelegung, boolean folgendesSportjahr,
                                Map<Angabe, String> sperren, List<KlasseSperre> klassen, String letzteStartgruppe,
                                boolean abgeschlossen) {
    }

    /**
     * @param geaendert  was sich geändert hat, in Worten
     * @param wechsel    wer durch das neue Datum die Klasse wechselt
     * @param hinweise   was das Büro danach prüfen sollte
     * @param neuDrucken abgehakte Drucksachen, die nicht mehr stimmen
     */
    public record Ergebnis(List<String> geaendert, List<TeilnehmerService.Klassenwechsel> wechsel, List<String> hinweise,
                           List<String> neuDrucken) {
    }

    private record Eintrag(String feld, String alt, String neu) {
    }

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final TurnierRepository turniere;
    private final TeilnehmerRepository teilnehmer;
    private final TeilnehmerService teilnehmerService;
    private final MannschaftRepository mannschaften;
    private final FinalmatchRepository finalmatches;
    private final ErgebnisRepository ergebnisse;
    private final RekordpruefungService rekorde;
    private final VorlageService vorlagen;
    private final AenderungService protokoll;
    private final EntityManager em;
    private final de.apollon.server.logo.LogoService logos;

    public TurnierAenderungService(TurnierRepository turniere, TeilnehmerRepository teilnehmer,
                                   TeilnehmerService teilnehmerService, MannschaftRepository mannschaften,
                                   FinalmatchRepository finalmatches, ErgebnisRepository ergebnisse,
                                   RekordpruefungService rekorde, VorlageService vorlagen, AenderungService protokoll,
                                   EntityManager em, de.apollon.server.logo.LogoService logos) {
        this.logos = logos;
        this.turniere = turniere;
        this.teilnehmer = teilnehmer;
        this.teilnehmerService = teilnehmerService;
        this.mannschaften = mannschaften;
        this.finalmatches = finalmatches;
        this.ergebnisse = ergebnisse;
        this.rekorde = rekorde;
        this.vorlagen = vorlagen;
        this.protokoll = protokoll;
        this.em = em;
    }

    // ------------------------------------------------------------------ Lesen

    @Transactional(readOnly = true)
    public Einstellungen einstellungen(long turnierId) {
        Turnier t = turnier(turnierId);
        Bestand b = bestand(t);
        List<KlasseSperre> klassen = t.getKlassen().stream().map(k -> new KlasseSperre(k.getBogenklasse(), k.getAltersgruppe(),
                k.getGeschlecht(), b.klasseEntfernen(k).orElse(null), Aenderbarkeit.finalgroesse(k.getName(), b.finale(k)).orElse(null),
                b.teilnehmer(k) == 0 ? null : Aenderbarkeit.grund(Angabe.KLASSE_STARTGRUPPE, b.lage()).orElse(null))).toList();
        var vb = vorlagen.vorbelegung(vorlagen.ausTurnier(turnierId, t.getName()), "turnier:" + turnierId, t.getName(),
                null, t.getDatum(), false, List.of());
        return new Einstellungen(t.getVersion(), vb, t.isFolgendesSportjahr(), Aenderbarkeit.gruende(b.lage()), klassen,
                b.startgruppeEntfernen(t.getDurchgaenge()).orElse(null), t.isAbgeschlossen());
    }

    /** Was schon am Turnier hängt. */
    private record Bestand(Turnier turnier, List<Teilnehmer> teilnehmer, List<Mannschaft> mannschaften,
                           List<Finalmatch> finals, boolean ergebnisse) {

        Aenderbarkeit.Lage lage() {
            return new Aenderbarkeit.Lage(teilnehmer.size(), ergebnisse, !finals.isEmpty(), !mannschaften.isEmpty());
        }

        int teilnehmer(Klasse k) {
            return (int) teilnehmer.stream().filter(x -> x.getKlasse().getId().equals(k.getId())).count();
        }

        boolean finale(Klasse k) {
            return finals.stream().anyMatch(m -> m.getKlasse().getId().equals(k.getId()));
        }

        Optional<String> klasseEntfernen(Klasse k) {
            return Aenderbarkeit.klasseEntfernen(k.getName(), teilnehmer(k),
                    (int) mannschaften.stream().filter(m -> m.getKlasse().getId().equals(k.getId())).count());
        }

        Optional<String> startgruppeEntfernen(int nummer) {
            return Aenderbarkeit.startgruppeEntfernen(nummer, turnier.getDurchgaenge(),
                    (int) teilnehmer.stream().filter(x -> x.getDurchgang() == nummer).count());
        }
    }

    private Bestand bestand(Turnier t) {
        List<Mannschaft> m = mannschaften.jedeArtImTurnier(t.getId());
        return new Bestand(t, teilnehmer.alleImTurnier(t.getId()), m, finalmatches.imTurnier(t.getId()),
                ergebnisse.anzahlImTurnier(t.getId()) > 0);
    }

    // ------------------------------------------------------------------ Ändern

    /** @param nurPruefen Vorschau: alles durchspielen und am Ende verwerfen */
    public Ergebnis aendern(long turnierId, Wunsch w, boolean nurPruefen) {
        Turnier t = turnier(turnierId);
        if (w.version() == null || w.version() != t.getVersion()) {
            throw new ObjectOptimisticLockingFailureException(Turnier.class, turnierId);
        }
        if (w.klassen() == null || w.klassen().isEmpty()) throw new IllegalArgumentException("Bitte mindestens eine Klasse auswählen.");
        if (w.datum() == null) throw new IllegalArgumentException("An welchem Tag findet das Turnier statt?");
        Bestand b = bestand(t);
        List<Eintrag> log = new ArrayList<>();
        List<String> hinweise = new ArrayList<>();
        Set<DruckService.Dokument> betroffen = new LinkedHashSet<>();
        Map<Long, Integer> klassenVorher = teilnehmerService.klassenvorschlaege(t);

        texte(t, w, log, betroffen);
        grundlagen(t, w, b, log);
        boolean datumNeu = datum(t, w, b, log, betroffen);
        startgruppen(t, w, b, log, betroffen);
        optionen(t, w, b, log);
        klassen(t, w, b, log, betroffen);
        mannschaftsgruppen(t, w, b, log);
        platzplanung(t, w, b, log);
        schiessleitung(t, w, b, log, hinweise, betroffen);
        rekorde(t, w, log);

        List<TeilnehmerService.Klassenwechsel> wechsel = datumNeu
                ? teilnehmerService.klassenNeuErmitteln(t, klassenVorher, hinweise) : List.of();
        if (!wechsel.isEmpty()) {
            betroffen.addAll(List.of(DruckService.Dokument.values()));
            hinweise.add("Wer die Klasse wechselt, verliert den Startplatz. Bitte danach den Scheibenplan prüfen.");
        }

        List<String> neuDrucken = betroffen.stream().filter(d -> t.getGedruckt().contains(d.name()))
                .map(DruckService.Dokument::titel).toList();
        List<String> geaendert = log.stream().map(e -> e.feld() + ": " + (e.neu() == null ? "entfernt" : e.neu())).toList();
        if (nurPruefen) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        } else {
            // Auch wenn nur Klassen oder Termine anders sind, soll ein zweites offenes Fenster es merken
            em.lock(t, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
            em.flush();
            for (Eintrag e : log) {
                protokoll.protokolliere(t, Aenderungsart.TURNIER, null, null, null, e.feld(), e.alt(), e.neu());
            }
        }
        return new Ergebnis(geaendert, wechsel, hinweise, neuDrucken);
    }

    private void texte(Turnier t, Wunsch w, List<Eintrag> log, Set<DruckService.Dokument> betroffen) {
        if (w.name() == null || w.name().isBlank()) throw new IllegalArgumentException("Wie soll das Turnier heißen?");
        int vorher = log.size();
        if (merke(log, "Name", t.getName(), w.name().trim())) t.umbenennen(w.name());
        if (merke(log, "Ort", t.getOrt(), text(w.ort()))) t.setOrt(text(w.ort()));
        if (merke(log, "Ausrichter", t.getVeranstalter(), text(w.veranstalter()))) t.setVeranstalter(text(w.veranstalter()));
        if (log.size() > vorher) betroffen.addAll(List.of(DruckService.Dokument.values()));
        // Nur schmückend, deshalb muss niemand neu drucken
        if (merke(log, "Logo", logos.name(t.getLogoId()), logos.name(logos.geprueft(w.logo())))) t.setLogoId(w.logo());
        Meisterschaftstexte m = w.meisterschaftsdaten();
        if (!w.meisterschaft() || m == null) return;
        boolean e = merke(log, "Text für die Einladung", t.getEinladungText(), text(m.einladung()));
        boolean b = merke(log, "Bankverbindung", t.getBankverbindung(), text(m.bankverbindung()));
        boolean s = merke(log, "Text auf der Startkarte", t.getStartkartenText(), text(m.startkarte()));
        if (e || b || s) t.setTexte(text(m.einladung()), text(m.bankverbindung()), text(m.startkarte()));
        if (s) betroffen.add(DruckService.Dokument.STARTKARTEN);
        if (b) betroffen.addAll(List.of(DruckService.Dokument.STARTGELD, DruckService.Dokument.ABRECHNUNG));
        if (e || b) betroffen.add(DruckService.Dokument.EINLADUNG);
    }

    /** Regelwerk, Runde, Durchgänge je Startgruppe, Meisterschaft und Ebene. */
    private void grundlagen(Turnier t, Wunsch w, Bestand b, List<Eintrag> log) {
        int vorher = log.size();
        Regelwerk rw = w.regelwerk() == null ? t.getRegelwerk() : w.regelwerk();
        var runde = w.runde() == null || w.runde().isBlank() ? (rw == t.getRegelwerk() ? t.runde() : rw.definition().runden().get(0))
                : rw.definition().runde(w.runde());
        boolean rundeNeu = merke(log, "Runde", t.getRegelwerk().bezeichnung() + ", " + t.runde().name(),
                rw.bezeichnung() + ", " + runde.name());
        merke(log, "Durchgänge je Startgruppe", t.getDistanzen(), w.distanzen() == null ? t.getDistanzen() : w.distanzen());
        merke(log, "Meisterschaft", jaNein(t.isMeisterschaft()), jaNein(w.meisterschaft()));
        if (w.meisterschaft() && w.ebene() == null && t.getEbene() != null) {
            throw new IllegalArgumentException("Auf welcher Ebene wird die Meisterschaft geschossen?");
        }
        merke(log, "Ebene", t.getEbene() == null ? null : t.getEbene().bezeichnung(),
                !w.meisterschaft() || w.ebene() == null ? null : w.ebene().bezeichnung());
        if (log.size() == vorher) return;
        verlange(Angabe.GRUNDLAGEN, b);
        if (rundeNeu) {
            t.setRunde(rw, runde);
            // Erst löschen, dann neu anlegen, sonst sind die Klassennummern kurz doppelt vergeben
            em.flush();
        }
        t.setEbene(w.meisterschaft() ? w.ebene() : null);
    }

    private boolean datum(Turnier t, Wunsch w, Bestand b, List<Eintrag> log, Set<DruckService.Dokument> betroffen) {
        boolean folgendes = w.meisterschaft() && Boolean.TRUE.equals(w.folgendesSportjahr());
        boolean d = merke(log, "Turniertag", TAG.format(t.getDatum()), TAG.format(w.datum()));
        boolean s = merke(log, "Klassen des folgenden Sportjahres", jaNein(t.isFolgendesSportjahr()), jaNein(folgendes));
        if (folgendes && !t.regeln().folgendesSportjahrErlaubt(t.runde(), w.ebene(), w.datum())) {
            throw new IllegalArgumentException("An diesem Tag gelten die Klassen des folgenden Sportjahres nicht. Bitte in Schritt 4 abschalten.");
        }
        if (!d && !s) return false;
        verlange(Angabe.DATUM, b);
        t.setDatum(w.datum());
        t.setFolgendesSportjahr(folgendes);
        betroffen.addAll(List.of(DruckService.Dokument.values()));
        return true;
    }

    private static void startgruppen(Turnier t, Wunsch w, Bestand b, List<Eintrag> log, Set<DruckService.Dokument> betroffen) {
        int neu = w.durchgaenge() == null ? t.getDurchgaenge() : w.durchgaenge();
        for (int n = t.getDurchgaenge(); n > neu; n--) {
            int nummer = n;
            // Die Reihenfolge von hinten macht jede entfernte Startgruppe zur jeweils letzten
            Aenderbarkeit.startgruppeEntfernen(nummer, nummer, (int) b.teilnehmer().stream()
                    .filter(x -> x.getDurchgang() == nummer).count()).ifPresent(TurnierAenderungService::lehneAb);
        }
        Map<Integer, String> alt = termine(t);
        t.setStartgruppen(neu, w.distanzen() == null ? t.getDistanzen() : w.distanzen(), w.termine() == null ? List.of()
                : w.termine().stream().map(x -> x == null ? null : new Turnier.Termin(x.datum(), x.uhrzeit())).toList());
        Map<Integer, String> jetzt = termine(t);
        Set<Integer> nummern = new java.util.TreeSet<>(alt.keySet());
        nummern.addAll(jetzt.keySet());
        for (int n : nummern) {
            if (merke(log, n + ". Startgruppe", alt.get(n), jetzt.get(n))) betroffen.addAll(List.of(DruckService.Dokument.values()));
        }
    }

    private static Map<Integer, String> termine(Turnier t) {
        Map<Integer, String> m = new LinkedHashMap<>();
        for (Durchgang d : t.getDurchgangsplan()) {
            m.put(d.getNummer(), TAG.format(d.getDatum() == null ? t.getDatum() : d.getDatum())
                    + (d.getStartzeit() == null ? "" : ", " + d.getStartzeit().toLocalTime() + " Uhr"));
        }
        return m;
    }

    private void optionen(Turnier t, Wunsch w, Bestand b, List<Eintrag> log) {
        boolean mannschaft = w.mannschaften() == null || w.mannschaften();
        if (merke(log, "Finale", jaNein(t.isFinale()), jaNein(w.finale()))) verlange(Angabe.FINALE, b);
        merke(log, "Rekorde prüfen", jaNein(t.isRekorde()), jaNein(w.rekorde()));
        String regel = !mannschaft ? null : w.mannschaftsregel() != null ? w.mannschaftsregel() : t.getMannschaftsregel();
        boolean verein = mannschaft && w.vereinsmannschaften();
        int vorher = log.size();
        merke(log, "Mannschaftswertung", jaNein(t.isMannschaften()), jaNein(mannschaft));
        if (mannschaft && t.isMannschaften()) merke(log, "Mannschaftsregel", regelname(t.getMannschaftsregel()), regelname(regel));
        merke(log, "Vereinsmannschaften", jaNein(t.isVereinsmannschaften()), jaNein(verein));
        boolean nur = mannschaft && w.nurMannschaften();
        merke(log, "Nur Mannschaftswertung", jaNein(t.isNurMannschaften()), jaNein(nur));
        boolean mannschaftNeu = log.size() > vorher;
        if (mannschaftNeu) verlange(Angabe.MANNSCHAFTEN, b);
        t.setOptionen(w.meisterschaft(), w.finale(), w.rekorde(), mannschaft);
        if (mannschaftNeu || !b.lage().ergebnisse()) t.setMannschaftsbildung(regel, verein);
        t.setNurMannschaften(nur);
        boolean international = Boolean.TRUE.equals(w.international());
        if (merke(log, "Schützen aus verschiedenen Ländern", jaNein(t.isInternational()), jaNein(international))) {
            t.setInternational(international);
        }
    }

    private void klassen(Turnier t, Wunsch w, Bestand b, List<Eintrag> log, Set<DruckService.Dokument> betroffen) {
        Map<Klassenkennung, KlasseAngabe> gewuenscht = new LinkedHashMap<>();
        for (KlasseAngabe k : w.klassen()) gewuenscht.put(k.kennung(), k);
        for (Klasse k : t.getKlassen()) {
            if (gewuenscht.containsKey(k.kennung())) continue;
            b.klasseEntfernen(k).ifPresent(TurnierAenderungService::lehneAb);
            log.add(new Eintrag("Klasse " + k.getName(), "angeboten", null));
            t.klasseEntfernen(k);
        }
        Map<Klassenkennung, Wettkampfklasse> erlaubt = t.regeln().katalog(t.runde(), null).stream()
                .collect(Collectors.toMap(Wettkampfklasse::kennung, x -> x));
        // Startgeld gilt in W1 für alle Klassen, verglichen wird mit der ersten
        BigDecimal startgeldAlt = t.getKlassen().isEmpty() ? null : t.getKlassen().get(0).getStartgeld();
        for (var e : gewuenscht.entrySet()) {
            KlasseAngabe a = e.getValue();
            Klasse k = t.klasse(e.getKey()).orElse(null);
            if (k == null) {
                Wettkampfklasse wk = erlaubt.get(e.getKey());
                if (wk == null) throw new IllegalArgumentException("Eine gewählte Klasse gibt es bei " + t.runde().name() + " nicht.");
                t.klasseHinzufuegen(wk, a.finalgroesse() == null ? t.finalVorschlag(wk.kennung()) : a.finalgroesse(), a.durchgang());
                Klasse neu = t.klasse(wk.kennung()).orElseThrow();
                neu.setPlaetze(a.plaetze());
                neu.setStartgeld(startgeldAlt);
                log.add(new Eintrag("Klasse " + wk.name(), null, "angeboten"));
                continue;
            }
            int groesse = !w.finale() || t.isNurMannschaften() ? 0 : a.finalgroesse() == null ? k.getFinalEinzel() : a.finalgroesse();
            if (merke(log, "Finale " + k.getName(), finaltext(k.getFinalEinzel()), finaltext(groesse))) {
                Aenderbarkeit.finalgroesse(k.getName(), b.finale(k)).ifPresent(TurnierAenderungService::lehneAb);
                k.setFinalEinzel(groesse);
            }
            Integer gruppe = t.getDurchgaenge() > 1 ? a.durchgang() : null;
            if (merke(log, "Startgruppe " + k.getName(), gruppe(k.getDurchgang()), gruppe(gruppe))) {
                List<Teilnehmer> dabei = b.teilnehmer().stream().filter(x -> x.getKlasse().getId().equals(k.getId())).toList();
                if (!dabei.isEmpty()) verlange(Angabe.KLASSE_STARTGRUPPE, b);
                k.setDurchgang(gruppe);
                if (gruppe != null) dabei.forEach(x -> x.setDurchgang(gruppe));
                if (!dabei.isEmpty()) betroffen.addAll(List.of(DruckService.Dokument.values()));
            }
        }
        if (w.meisterschaft() && w.meisterschaftsdaten() != null) {
            BigDecimal neu = w.meisterschaftsdaten().startgeld();
            if (merke(log, "Startgeld", euro(startgeldAlt), euro(neu))) {
                t.getKlassen().forEach(k -> k.setStartgeld(neu));
                betroffen.addAll(List.of(DruckService.Dokument.STARTGELD, DruckService.Dokument.STARTKARTEN,
                        DruckService.Dokument.EINLADUNG, DruckService.Dokument.ABRECHNUNG));
            }
            BigDecimal jeTeam = t.isMannschaften() ? w.meisterschaftsdaten().startgeldMannschaft() : null;
            if (merke(log, "Startgeld je Mannschaft", euro(t.getStartgeldMannschaft()), euro(jeTeam))) {
                t.setStartgeldMannschaft(jeTeam);
                betroffen.addAll(List.of(DruckService.Dokument.STARTGELD, DruckService.Dokument.EINLADUNG, DruckService.Dokument.ABRECHNUNG));
            }
        }
    }

    /** Welche Klassen zusammen in einer Mannschaft schießen (14 M11). Ohne Angabe bleibt, was gilt. */
    private static void mannschaftsgruppen(Turnier t, Wunsch w, Bestand b, List<Eintrag> log) {
        if (!t.isMannschaften() || w.klassen().stream().allMatch(k -> k.mannschaftIn() == null)) return;
        Map<Klassenkennung, Klassenkennung> vorher = t.mannschaftsgruppen();
        Map<Klassenkennung, String> in = new java.util.HashMap<>();
        w.klassen().forEach(k -> in.put(k.kennung(), k.mannschaftIn()));
        int anfang = log.size();
        List<Integer> nummern = t.getKlassen().stream().map(Klasse::getMannschaftIn).toList();
        t.setMannschaftsgruppen(in);
        Map<Klassenkennung, Klassenkennung> nachher = t.mannschaftsgruppen();
        for (Klasse k : t.getKlassen()) {
            merke(log, "Mannschaft " + k.getName(), t.klasse(vorher.get(k.kennung())).map(Klasse::getName).orElse(null),
                    t.klasse(nachher.get(k.kennung())).map(Klasse::getName).orElse(null));
        }
        if (log.size() > anfang) verlange(Angabe.MANNSCHAFTEN, b);
        else t.mannschaftInZuruecksetzen(nummern);
    }

    private void platzplanung(Turnier t, Wunsch w, Bestand b, List<Eintrag> log) {
        int vorher = log.size();
        Integer je = w.scheiben() == null ? null : w.schuetzenJeScheibe() == null ? Platzverteilung.SCHUETZEN_JE_SCHEIBE : w.schuetzenJeScheibe();
        boolean jeKlasse = w.scheiben() != null && Boolean.TRUE.equals(w.plaetzeJeKlasse());
        merke(log, t.scheibenwort(), t.getScheiben(), w.scheiben());
        merke(log, "Schützen je Scheibe", t.getSchuetzenJeScheibe(), je);
        merke(log, "Plätze je Klasse", jaNein(t.isPlaetzeJeKlasse()), jaNein(jeKlasse));
        merke(log, "Mindestzahl je Klasse", t.getMindestzahlKlasse(), w.mindestzahlKlasse());
        Map<Klasse, Integer> neu = new LinkedHashMap<>();
        for (KlasseAngabe a : w.klassen()) {
            Klasse k = t.klasse(a.kennung()).orElseThrow();
            Integer p = jeKlasse ? a.plaetze() : null;
            if (merke(log, "Plätze " + k.getName(), k.getPlaetze(), p)) neu.put(k, p);
        }
        if (log.size() == vorher) return;
        verlange(Angabe.SCHEIBEN, b);
        t.setPlatzplanung(w.scheiben(), w.schuetzenJeScheibe() == null ? Platzverteilung.SCHUETZEN_JE_SCHEIBE : w.schuetzenJeScheibe(),
                jeKlasse, w.mindestzahlKlasse());
        neu.forEach(Klasse::setPlaetze);
    }

    private static void schiessleitung(Turnier t, Wunsch w, Bestand b, List<Eintrag> log, List<String> hinweise,
                                       Set<DruckService.Dokument> betroffen) {
        Schiessleitung neu = w.schiessleitung() == null && t.getSchiessleitung() == null ? null
                : Schiessleitung.fuer(t.runde(), w.schiessleitung());
        if (!merke(log, "Schießleitung", t.getSchiessleitung() == null ? null : t.getSchiessleitung().bezeichnung(),
                neu == null ? null : neu.bezeichnung())) return;
        verlange(Angabe.SCHIESSLEITUNG, b);
        t.setSchiessleitung(neu);
        betroffen.add(DruckService.Dokument.AUFLAGENPLAN);
        if (b.teilnehmer().stream().anyMatch(x -> x.startplatz() != null)) {
            hinweise.add("Der Scheibenplan bleibt, wie er ist. In Station 3 lässt er sich zur neuen Schießleitung hin sortieren.");
        }
    }

    private void rekorde(Turnier t, Wunsch w, List<Eintrag> log) {
        List<RekordpruefungService.Angabe> neu = !w.rekorde() ? List.of() : w.rekordebenen() == null ? List.of() : w.rekordebenen();
        // Turniere von vor 07 F2 prüfen Rekorde ohne Ebenen. Solange daran nichts geändert wird, bleibt das so
        if (rekorde.angaben(t.getId()).isEmpty() && neu.isEmpty()) return;
        String alt = text(RekordpruefungService.beschreibung(rekorde.angaben(t.getId())));
        rekorde.speichern(t, neu);
        merke(log, "Rekordwertung", alt, text(RekordpruefungService.beschreibung(rekorde.angaben(t.getId()))));
    }

    // ------------------------------------------------------------------ Hilfen

    /** Hält eine Abweichung fest. @return true, wenn sich der Wert ändert */
    private static boolean merke(List<Eintrag> log, String feld, Object alt, Object neu) {
        String a = alt == null ? null : alt.toString();
        String n = neu == null ? null : neu.toString();
        if (Objects.equals(a, n)) return false;
        log.add(new Eintrag(feld, a, n));
        return true;
    }

    private static void verlange(Angabe a, Bestand b) {
        Aenderbarkeit.grund(a, b.lage()).ifPresent(TurnierAenderungService::lehneAb);
    }

    private static void lehneAb(String grund) {
        throw new IllegalArgumentException(grund);
    }

    private static String regelname(String schluessel) {
        return schluessel == null ? null : de.apollon.domain.mannschaft.Mannschaftsregel.vonSchluessel(schluessel).bezeichnung();
    }

    private static String finaltext(int groesse) {
        return groesse == 0 ? "kein Finale" : "höchstens " + groesse;
    }

    private static String gruppe(Integer n) {
        return n == null ? "frei" : n + ".";
    }

    private static String euro(BigDecimal b) {
        return b == null ? null : b.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString().replace('.', ',') + " Euro";
    }

    private static String jaNein(boolean b) {
        return b ? "ja" : "nein";
    }

    private static String text(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private Turnier turnier(long id) {
        return turniere.findById(id).orElseThrow(() -> new IllegalArgumentException("Dieses Turnier gibt es nicht."));
    }
}
