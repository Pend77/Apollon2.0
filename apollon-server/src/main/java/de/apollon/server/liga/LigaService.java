package de.apollon.server.liga;

import de.apollon.domain.liga.Ausschreibung;
import de.apollon.domain.liga.Ligamatch.Wertung;
import de.apollon.domain.liga.Ligaregel;
import de.apollon.domain.liga.Ligatabelle;
import de.apollon.domain.liga.Startnummern;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.protokoll.Begruendungspflicht;
import de.apollon.server.liga.LigaDaten.Abschluss;
import de.apollon.server.liga.LigaDaten.Angaben;
import de.apollon.server.liga.LigaDaten.Anzeige;
import de.apollon.server.liga.LigaDaten.Begegnung;
import de.apollon.server.liga.LigaDaten.Kopf;
import de.apollon.server.liga.LigaDaten.Mannschaft;
import de.apollon.server.liga.LigaDaten.MannschaftAngabe;
import de.apollon.server.liga.LigaDaten.Meldung;
import de.apollon.server.liga.LigaDaten.MeldungAngabe;
import de.apollon.server.liga.LigaDaten.NeuerSchuetze;
import de.apollon.server.liga.LigaDaten.Seite;
import de.apollon.server.liga.LigaDaten.Status;
import de.apollon.server.liga.LigaDaten.Tag;
import de.apollon.server.liga.LigaDaten.TagAngabe;
import de.apollon.server.liga.LigaDaten.Uebersicht;
import de.apollon.server.liga.LigaDaten.Wettkampftag;
import de.apollon.server.liga.LigaDaten.Zeile;
import de.apollon.server.protokoll.Aenderungskontext;
import de.apollon.server.stamm.StammProtokoll;
import de.apollon.server.stamm.Stammsicherung;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Ligen anlegen und führen: Mannschaften, Meldelisten, Wettkampftage, Tabelle und Abschluss (docs/19_Liga.md). */
@Service
@Transactional
public class LigaService {

    /** Bogenarten der Ligen (RSB 1.1). */
    public static final List<String> BOGEN = List.of("RECURVE", "BLANKBOGEN", "COMPOUND");

    private final JdbcTemplate jdbc;
    private final LigaLeser leser;
    private final StammProtokoll protokoll;
    private final Stammsicherung sicherung;

    public LigaService(JdbcTemplate jdbc, LigaLeser leser, StammProtokoll protokoll, Stammsicherung sicherung) {
        this.jdbc = jdbc;
        this.leser = leser;
        this.protokoll = protokoll;
        this.sicherung = sicherung;
    }

    // ------------------------------------------------------------------ Lesen

    @Transactional(readOnly = true)
    public List<Kopf> alle() {
        return leser.alle().stream().map(id -> leser.lies(id).kopf()).toList();
    }

    @Transactional(readOnly = true)
    public Uebersicht uebersicht(long id) {
        LigaLeser.Stand s = leser.lies(id);
        int bis = letzterGesetzter(s);
        List<String> h = new ArrayList<>();
        for (Mannschaft m : s.mannschaften()) {
            if (m.ausschluss()) {
                h.add(m.name() + " ist an " + m.ausfaelle() + " Wettkampftagen nicht angetreten. Nach der Ligaordnung (5.2.1) wird die Mannschaft "
                        + "ausgeschlossen, alle Ergebnisse mit ihr werden gestrichen. Das entscheidet die Ligaleitung.");
            }
        }
        if (s.tabelle(bis).stream().anyMatch(Zeile::stechen)) {
            h.add("Mannschaften stehen auch nach dem direkten Vergleich gleich. Jetzt entscheidet ein Stechen (Ausschreibung 2.3).");
        }
        if (!s.kopf().ausschreibung().nenntAlleBogenarten() && !"RECURVE".equals(s.kopf().bogenklasse())) {
            h.add("Apollon wertet " + s.kopf().bogen() + " wie Recurve in Sätzen. Bitte mit der Ausschreibung der Liga vergleichen.");
        }
        return new Uebersicht(s.kopf(), s.mannschaften(), s.tage(), s.tabelle(bis), s.vorlaeufig(bis), aufAbstieg(s.kopf()), h);
    }

    /** Nur unter einer gültigen Abschlusstabelle (RSB-A 5). */
    static String aufAbstieg(Kopf k) {
        return k.abschluss() == null || k.abschluss() == Abschluss.GESTRICHEN ? null : k.ausschreibung().aufAbstieg(k.stufe());
    }

    private static int letzterGesetzter(LigaLeser.Stand s) {
        return s.tage().stream().filter(Tag::gesetzt).mapToInt(Tag::nummer).max().orElse(0);
    }

    @Transactional(readOnly = true)
    public Wettkampftag tag(long id, int nummer) {
        LigaLeser.Stand s = leser.lies(id);
        Tag t = s.tag(nummer);
        List<Seite> liste = t.gesetzt()
                ? s.amTag(nummer).stream().flatMap(b -> java.util.stream.Stream.of(b.a(), b.b())).filter(Objects::nonNull).distinct()
                .sorted(Comparator.comparingInt(Seite::setzplatz)).toList()
                : setzliste(s, nummer);
        List<String> h = new ArrayList<>();
        String ohne = liste.stream().map(x -> s.mannschaft(x.id())).filter(m -> m.gestrichen() == null && m.meldungen().isEmpty()).map(Mannschaft::name)
                .collect(java.util.stream.Collectors.joining(", "));
        if (!ohne.isEmpty()) h.add("Ohne Meldeliste: " + ohne + ". Der Meldezettel wird dann mit leeren Zeilen gedruckt.");
        return new Wettkampftag(s.kopf(), t, liste, s.amTag(nummer), s.aktuellesMatch(nummer), h);
    }

    /** Vorschlag der Setzliste: am ersten Tag die Saison, danach die Tabelle (DSB 1.3, 1.4). */
    private static List<Seite> setzliste(LigaLeser.Stand s, int nummer) {
        List<Seite> out = new ArrayList<>();
        for (Ligatabelle.Zeile z : s.rechne(nummer - 1)) {
            if (!z.gestrichen()) out.add(new Seite(z.id(), s.mannschaft(z.id()).name(), out.size() + 1));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public Anzeige anzeige(long id) {
        LigaLeser.Stand s = leser.lies(id);
        Tag t = s.laufend() != null ? s.laufend() : s.tage().stream().filter(Tag::gesetzt).reduce((a, b) -> b).orElse(null);
        int bis = t == null ? 0 : t.nummer();
        return new Anzeige(s.kopf(), t, s.tabelle(bis), s.vorlaeufig(bis), t == null ? List.of() : s.amTag(bis), t == null ? null : s.aktuellesMatch(bis));
    }

    /** Neue Saison mit denselben Mannschaften, gesetzt nach der Abschlusstabelle (DSB 1.3). */
    @Transactional(readOnly = true)
    public Angaben neueSaison(long vorige) {
        LigaLeser.Stand s = leser.lies(vorige);
        List<MannschaftAngabe> m = new ArrayList<>();
        for (Ligatabelle.Zeile z : s.rechne(letzterGesetzter(s))) {
            Mannschaft x = s.mannschaft(z.id());
            if (!z.gestrichen()) m.add(new MannschaftAngabe(null, x.name(), x.vereinId(), x.verein(), m.size() + 1));
        }
        int alt = s.kopf().saison();
        String name = s.kopf().name().replace(LigaLeser.saisonText(alt), LigaLeser.saisonText(alt + 1));
        return new Angaben(name, alt + 1, s.kopf().stufe(), s.kopf().ausschreibung(), Startnummern.BEREICH, s.kopf().bogenklasse(), vorige, m, s.tage().stream().map(t -> new TagAngabe(null, null, null)).toList());
    }

    // ------------------------------------------------------------------ Anlegen und ändern

    public long anlegen(Angaben a) {
        pruefe(a);
        jdbc.update("INSERT INTO liga (name, saison, stufe, ausschreibung, startnummern, bogenklasse, vorige_liga_id) VALUES (?,?,?,?,?,?,?)", a.name().trim(), a.saison(),
                leer(a.stufe()), (a.ausschreibung() == null ? Ausschreibung.RSB : a.ausschreibung()).name(),
                (a.startnummern() == null ? Startnummern.BEREICH : a.startnummern()).name(), a.bogenklasse(), a.vorigeId());
        long id = jdbc.queryForObject("SELECT MAX(id) FROM liga", Long.class);
        for (MannschaftAngabe m : a.mannschaften()) mannschaftAnlegen(id, m, m.setzplatz());
        tageSetzen(id, a.tage(), List.of());
        return id;
    }

    /** Ändert Name, Termine und Mannschaften. Mannschaften und Setzplätze stehen fest, sobald es einen Spielplan gibt. */
    public Uebersicht aendern(long id, Angaben a) {
        LigaLeser.Stand s = offen(id);
        pruefe(a);
        boolean begonnen = s.tage().stream().anyMatch(Tag::gesetzt);
        if (begonnen) {
            Set<Long> bleiben = new HashSet<>(a.mannschaften().stream().map(MannschaftAngabe::id).filter(Objects::nonNull).toList());
            boolean gleich = a.mannschaften().size() == s.mannschaften().size() && s.mannschaften().stream().allMatch(m -> bleiben.contains(m.id()))
                    && a.mannschaften().stream().allMatch(m -> m.id() != null && s.mannschaft(m.id()).setzplatz() == m.setzplatz());
            if (!gleich || !a.bogenklasse().equals(s.kopf().bogenklasse()) || a.saison() != s.kopf().saison()) {
                throw new IllegalArgumentException("Es gibt schon einen Spielplan. Mannschaften, Setzplätze, Saison und Bogenart lassen sich nicht mehr ändern. "
                        + "Eine Mannschaft, die aufhört, bitte streichen.");
            }
        }
        // Sie steuert den direkten Vergleich und damit auch eine Tabelle, die schon feststeht
        Ausschreibung nach = a.ausschreibung() == null ? s.kopf().ausschreibung() : a.ausschreibung();
        if (begonnen) schreibe(id, s.kopf().name(), "Ausschreibung", s.kopf().ausschreibung(), nach);
        jdbc.update("UPDATE liga SET name = ?, saison = ?, stufe = ?, ausschreibung = ?, bogenklasse = ? WHERE id = ?", a.name().trim(), a.saison(), leer(a.stufe()), nach.name(), a.bogenklasse(), id);
        for (Mannschaft m : s.mannschaften()) {
            if (a.mannschaften().stream().noneMatch(x -> Objects.equals(x.id(), m.id()))) jdbc.update("DELETE FROM liga_mannschaft WHERE id = ?", m.id());
        }
        Set<Integer> nummern = new HashSet<>(s.mannschaften().stream().filter(m -> a.mannschaften().stream().anyMatch(x -> Objects.equals(x.id(), m.id())))
                .map(Mannschaft::nummer).toList());
        for (MannschaftAngabe m : a.mannschaften()) {
            if (m.id() == null) {
                // Eine Mannschaft, die nachrückt, bekommt den ersten freien Bereich
                int nr = nummern.contains(m.setzplatz()) ? 1 : m.setzplatz();
                while (!nummern.add(nr)) nr++;
                mannschaftAnlegen(id, m, nr);
            }
            else {
                Mannschaft alt = s.mannschaft(m.id());
                if (begonnen) schreibe(id, alt.name(), "Name der Mannschaft", alt.name(), m.name().trim());
                jdbc.update("UPDATE liga_mannschaft SET name = ?, verein_id = ?, setzplatz = ? WHERE id = ?", m.name().trim(), verein(m), m.setzplatz(), m.id());
            }
        }
        tageSetzen(id, a.tage(), s.tage());
        return uebersicht(id);
    }

    private void mannschaftAnlegen(long ligaId, MannschaftAngabe m, int nummer) {
        jdbc.update("INSERT INTO liga_mannschaft (liga_id, verein_id, name, setzplatz, nummer) VALUES (?,?,?,?,?)", ligaId, verein(m), m.name().trim(), m.setzplatz(), nummer);
    }

    private Long verein(MannschaftAngabe m) {
        if (m.vereinId() != null || leer(m.verein()) == null) return m.vereinId();
        String name = m.verein().trim();
        List<Long> da = jdbc.queryForList("SELECT id FROM verein WHERE LOWER(name) = LOWER(?) ORDER BY id", Long.class, name);
        if (!da.isEmpty()) return da.get(0);
        jdbc.update("INSERT INTO verein (name) VALUES (?)", name);
        return jdbc.queryForObject("SELECT MAX(id) FROM verein", Long.class);
    }

    private void tageSetzen(long ligaId, List<TagAngabe> tage, List<Tag> alt) {
        for (int n = 1; n <= Math.max(tage.size(), alt.size()); n++) {
            if (n > tage.size()) {
                if (alt.get(n - 1).gesetzt()) throw new IllegalArgumentException("Der " + n + ". Wettkampftag hat schon einen Spielplan und bleibt.");
                jdbc.update("DELETE FROM liga_tag WHERE liga_id = ? AND nummer = ?", ligaId, n);
                continue;
            }
            TagAngabe t = tage.get(n - 1);
            if (jdbc.update("UPDATE liga_tag SET datum = ?, ort = ?, ausrichter = ? WHERE liga_id = ? AND nummer = ?", t.datum(), leer(t.ort()), leer(t.ausrichter()), ligaId, n) == 0) {
                jdbc.update("INSERT INTO liga_tag (liga_id, nummer, datum, ort, ausrichter) VALUES (?,?,?,?,?)", ligaId, n, t.datum(), leer(t.ort()), leer(t.ausrichter()));
            }
        }
    }

    private static void pruefe(Angaben a) {
        if (a.name() == null || a.name().isBlank()) throw new IllegalArgumentException("Wie heißt die Liga?");
        if (a.saison() == null || a.saison() < 2000 || a.saison() > 2100) throw new IllegalArgumentException("In welchem Jahr beginnt die Saison?");
        if (!BOGEN.contains(a.bogenklasse())) throw new IllegalArgumentException("Mit welchem Bogen wird geschossen?");
        List<MannschaftAngabe> m = a.mannschaften() == null ? List.of() : a.mannschaften();
        if (m.size() < 2) throw new IllegalArgumentException("Welche Mannschaften schießen mit? Es braucht mindestens zwei.");
        if (m.size() > Ligaregel.MANNSCHAFTEN) throw new IllegalArgumentException("Eine Liga hat höchstens " + Ligaregel.MANNSCHAFTEN + " Mannschaften.");
        Set<String> namen = new HashSet<>();
        Set<Integer> plaetze = new HashSet<>();
        for (MannschaftAngabe x : m) {
            if (x.name() == null || x.name().isBlank()) throw new IllegalArgumentException("Eine Mannschaft hat noch keinen Namen.");
            if (!namen.add(x.name().trim().toLowerCase())) throw new IllegalArgumentException("Die Mannschaft " + x.name().trim() + " steht zweimal in der Liste.");
            if (x.setzplatz() == null || x.setzplatz() < 1 || x.setzplatz() > m.size() || !plaetze.add(x.setzplatz())) {
                throw new IllegalArgumentException("Jede Mannschaft braucht einen eigenen Setzplatz von 1 bis " + m.size() + ".");
            }
        }
        if (a.tage() == null || a.tage().isEmpty()) throw new IllegalArgumentException("Wie viele Wettkampftage gibt es?");
        if (a.tage().size() > 10) throw new IllegalArgumentException("Mehr als 10 Wettkampftage sind nicht vorgesehen.");
        LocalDate vorher = null;
        for (TagAngabe t : a.tage()) {
            if (t.datum() == null) continue;
            if (vorher != null && t.datum().isBefore(vorher)) throw new IllegalArgumentException("Die Wettkampftage sind nicht in der Reihenfolge ihrer Termine.");
            vorher = t.datum();
        }
    }

    // ------------------------------------------------------------------ Meldeliste

    public Uebersicht melden(long id, long mannschaft, MeldungAngabe a) {
        LigaLeser.Stand s = offen(id);
        Mannschaft m = s.mannschaft(mannschaft);
        if (a.schuetzeId() == null && a.neu() == null) throw new IllegalArgumentException("Welcher Schütze wird gemeldet?");
        long wer = a.schuetzeId() != null ? a.schuetzeId() : schuetze(a.neu(), m.vereinId());
        if (m.meldungen().stream().anyMatch(x -> x.schuetzeId() == wer)) throw new IllegalArgumentException("Dieser Schütze steht schon auf der Meldeliste.");
        // Die Startnummer gilt bis zum Ende der Saison (DSB 3.5, RSB-A 3.4)
        int nr = a.startnummer() != null ? a.startnummer() : s.kopf().startnummern().naechste(m.nummer(), m.meldungen().stream().map(Meldung::startnummer).toList());
        pruefeStartnummer(m, nr, null);
        jdbc.update("INSERT INTO liga_meldung (mannschaft_id, schuetze_id, startnummer, auslaender, gesperrt, gemeldet_am) VALUES (?,?,?,?,?,?)",
                mannschaft, wer, nr, a.auslaender(), a.gesperrt(), a.gemeldetAm() == null ? LocalDate.now() : a.gemeldetAm());
        return uebersicht(id);
    }

    /** Innerhalb einer Mannschaft gibt es jede Nummer einmal. In verschiedenen Mannschaften darf sie gleich sein. */
    private static void pruefeStartnummer(Mannschaft m, int nr, Long ausser) {
        if (nr < 1 || nr > Startnummern.HOECHSTE) throw new IllegalArgumentException("Eine Startnummer geht von 1 bis " + Startnummern.HOECHSTE + ".");
        m.meldungen().stream().filter(x -> x.startnummer() == nr && !Objects.equals(x.id(), ausser)).findFirst().ifPresent(x -> {
            throw new IllegalArgumentException("Die Startnummer " + nr + " hat in dieser Mannschaft schon " + x.name() + ".");
        });
    }

    /** Wer mit Namen und Geburtsdatum schon im Stamm steht, wird nicht doppelt angelegt. */
    private long schuetze(NeuerSchuetze n, Long verein) {
        if (leer(n.vorname()) == null || leer(n.nachname()) == null) throw new IllegalArgumentException("Wie heißt der Schütze?");
        if (n.geschlecht() != Geschlecht.MAENNLICH && n.geschlecht() != Geschlecht.WEIBLICH) throw new IllegalArgumentException("Mann oder Frau?");
        List<Long> da = jdbc.queryForList("SELECT id FROM schuetze WHERE geloescht = FALSE AND LOWER(vorname) = LOWER(?) AND LOWER(nachname) = LOWER(?) "
                + "AND geburtsdatum IS NOT DISTINCT FROM CAST(? AS DATE) AND geschlecht = ? AND verein_id IS NOT DISTINCT FROM CAST(? AS BIGINT) ORDER BY id", Long.class,
                n.vorname().trim(), n.nachname().trim(), n.geburtsdatum(), n.geschlecht().name(), verein);
        if (!da.isEmpty()) return da.get(0);
        jdbc.update("INSERT INTO schuetze (vorname, nachname, geschlecht, geburtsdatum, verein_id) VALUES (?,?,?,?,?)", n.vorname().trim(), n.nachname().trim(),
                n.geschlecht().name(), n.geburtsdatum(), verein);
        return jdbc.queryForObject("SELECT MAX(id) FROM schuetze", Long.class);
    }

    public Uebersicht meldungAendern(long id, long meldung, MeldungAngabe a) {
        LigaLeser.Stand s = offen(id);
        Mannschaft m = mitMeldung(s, meldung);
        Meldung alt = m.meldungen().stream().filter(x -> x.id() == meldung).findFirst().orElseThrow();
        int nr = a.startnummer() == null ? alt.startnummer() : a.startnummer();
        pruefeStartnummer(m, nr, meldung);
        jdbc.update("UPDATE liga_meldung SET auslaender = ?, gesperrt = ?, gemeldet_am = ?, startnummer = ? WHERE id = ?", a.auslaender(), a.gesperrt(), a.gemeldetAm(), nr, meldung);
        String wer = m.name() + ", Startnummer " + alt.startnummer();
        if (alt.eingesetzt()) {
            schreibe(id, wer, "Startnummer", alt.startnummer(), nr);
            schreibe(id, wer, "Kennzeichen A", ja(alt.auslaender()), ja(a.auslaender()));
        }
        schreibe(id, wer, "Disqualifiziert", ja(alt.gesperrt()), ja(a.gesperrt()));
        return uebersicht(id);
    }

    /** Stellt eine Liga auf den 100er Bereich je Mannschaft um, solange noch kein Match amtlich ist. */
    public Uebersicht neuNummerieren(long id) {
        LigaLeser.Stand s = offen(id);
        if (jdbc.queryForObject("SELECT COUNT(*) FROM liga_begegnung b JOIN liga_tag t ON t.id = b.tag_id WHERE t.liga_id = ? AND b.amtlich", Integer.class, id) > 0) {
            throw new IllegalArgumentException("Es gibt schon amtliche Ergebnisse. Die Startnummern gelten bis zum Ende der Saison.");
        }
        for (Mannschaft m : s.mannschaften()) {
            int nr = Startnummern.BEREICH.erste(m.nummer());
            for (Meldung x : m.meldungen()) {
                if (x.eingesetzt()) schreibe(id, m.name() + ", Startnummer " + x.startnummer(), "Startnummer", x.startnummer(), nr);
                jdbc.update("UPDATE liga_meldung SET startnummer = ? WHERE id = ?", nr++, x.id());
            }
        }
        jdbc.update("UPDATE liga SET startnummern = ? WHERE id = ?", Startnummern.BEREICH.name(), id);
        return uebersicht(id);
    }

    public Uebersicht meldungLoeschen(long id, long meldung) {
        Mannschaft m = mitMeldung(offen(id), meldung);
        if (m.meldungen().stream().anyMatch(x -> x.id() == meldung && x.eingesetzt())) {
            throw new IllegalArgumentException("Dieser Schütze hat schon geschossen und bleibt auf der Meldeliste.");
        }
        jdbc.update("DELETE FROM liga_meldung WHERE id = ?", meldung);
        return uebersicht(id);
    }

    private static Mannschaft mitMeldung(LigaLeser.Stand s, long meldung) {
        return s.mannschaften().stream().filter(m -> m.meldungen().stream().anyMatch(x -> x.id() == meldung)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Diese Meldung gibt es nicht."));
    }

    // ------------------------------------------------------------------ Wettkampftag

    /** Spielplan mit den Paarungen der Ausschreibung. Der Wettkampftag davor muss amtlich sein, seine Tabelle setzt den nächsten. */
    public Wettkampftag spielplan(long id, int nummer) {
        LigaLeser.Stand s = offen(id);
        Tag t = s.tag(nummer);
        if (t.gesetzt()) throw new IllegalArgumentException("Den Spielplan für diesen Wettkampftag gibt es schon.");
        if (nummer > 1 && !s.tag(nummer - 1).fertig()) {
            throw new IllegalArgumentException("Der " + (nummer - 1) + ". Wettkampftag ist noch nicht vollständig erfasst. Seine Tabelle setzt die Mannschaften für den nächsten.");
        }
        List<Seite> liste = setzliste(s, nummer);
        if (liste.size() < 2) throw new IllegalArgumentException("Es sind weniger als zwei Mannschaften übrig.");
        long tagId = jdbc.queryForObject("SELECT id FROM liga_tag WHERE liga_id = ? AND nummer = ?", Long.class, id, nummer);
        for (Seite x : liste) jdbc.update("INSERT INTO liga_setzplatz (tag_id, mannschaft_id, platz) VALUES (?,?,?)", tagId, x.id(), x.setzplatz());
        for (Ligaregel.Paarung p : Ligaregel.paarungen()) {
            Long a = p.setzplatzA() <= liste.size() ? liste.get(p.setzplatzA() - 1).id() : null;
            Long b = p.setzplatzB() <= liste.size() ? liste.get(p.setzplatzB() - 1).id() : null;
            if (a == null && b == null) continue;
            jdbc.update("INSERT INTO liga_begegnung (tag_id, match_nr, scheibe, mannschaft_a, mannschaft_b) VALUES (?,?,?,?,?)", tagId, p.match(), p.scheibe(), a, b);
        }
        return tag(id, nummer);
    }

    public Wettkampftag spielplanVerwerfen(long id, int nummer) {
        LigaLeser.Stand s = offen(id);
        s.tag(nummer);
        if (s.amTag(nummer).stream().anyMatch(b -> !b.saetze().isEmpty() || b.wertung() != Wertung.GESCHOSSEN || b.status() == Status.AMTLICH)) {
            throw new IllegalArgumentException("An diesem Wettkampftag gibt es schon Ergebnisse. Der Spielplan bleibt.");
        }
        jdbc.update("DELETE FROM liga_begegnung WHERE tag_id = (SELECT id FROM liga_tag WHERE liga_id = ? AND nummer = ?)", id, nummer);
        jdbc.update("DELETE FROM liga_setzplatz WHERE tag_id = (SELECT id FROM liga_tag WHERE liga_id = ? AND nummer = ?)", id, nummer);
        return tag(id, nummer);
    }

    /** Satzpunkte, die der Kampfrichter am Ende des Wettkampftages abzieht (DSB 10.6). */
    public Uebersicht abzug(long id, int nummer, long mannschaft, int punkte) {
        LigaLeser.Stand s = offen(id);
        if (punkte < 0 || punkte > 50) throw new IllegalArgumentException("Wie viele Satzpunkte werden abgezogen?");
        Integer alt = jdbc.query("SELECT abzug FROM liga_setzplatz WHERE mannschaft_id = ? AND tag_id = (SELECT id FROM liga_tag WHERE liga_id = ? AND nummer = ?)",
                rs -> rs.next() ? rs.getInt(1) : null, mannschaft, id, nummer);
        if (alt == null) throw new IllegalArgumentException("Diese Mannschaft steht an diesem Tag nicht im Spielplan.");
        schreibe(id, s.mannschaft(mannschaft).name(), "Abzug am " + nummer + ". Wettkampftag", alt + " Satzpunkte", punkte + " Satzpunkte");
        jdbc.update("UPDATE liga_setzplatz SET abzug = ? WHERE mannschaft_id = ? AND tag_id = (SELECT id FROM liga_tag WHERE liga_id = ? AND nummer = ?)", punkte, mannschaft, id, nummer);
        return uebersicht(id);
    }

    /** Streicht eine Mannschaft mit allen Ergebnissen (RSB 3.9, 5.2.1 c) oder nimmt das zurück. */
    public Uebersicht streichen(long id, long mannschaft, String grund) {
        LigaLeser.Stand s = offen(id);
        Mannschaft m = s.mannschaft(mannschaft);
        String neu = leer(grund);
        schreibe(id, m.name(), "Gestrichen", m.gestrichen() == null ? "nein" : m.gestrichen(), neu == null ? "nein" : neu);
        jdbc.update("UPDATE liga_mannschaft SET gestrichen_grund = ? WHERE id = ?", neu, mannschaft);
        return uebersicht(id);
    }

    /** @param reihenfolge Mannschaften, die gestochen haben, der Sieger zuerst (DSB 2.3 d) */
    public Uebersicht stechen(long id, List<Long> reihenfolge) {
        LigaLeser.Stand s = offen(id);
        if (s.tage().stream().anyMatch(t -> !t.fertig())) throw new IllegalArgumentException("Gestochen wird erst nach dem letzten Wettkampftag.");
        if (reihenfolge == null || reihenfolge.size() < 2 || new HashSet<>(reihenfolge).size() != reihenfolge.size()) {
            throw new IllegalArgumentException("In welcher Reihenfolge endete das Stechen?");
        }
        // Nur wer wirklich gleich steht: alle auf demselben Platz, solange noch kein Stechen eingetragen ist
        for (long m : reihenfolge) s.mannschaft(m);
        List<Integer> plaetze = ohneStechen(s, reihenfolge);
        if (plaetze.size() != 1) throw new IllegalArgumentException("Gestochen wird nur zwischen Mannschaften, die auf demselben Platz stehen.");
        for (int i = 0; i < reihenfolge.size(); i++) {
            Mannschaft m = s.mannschaft(reihenfolge.get(i));
            schreibe(id, m.name(), "Stechen", m.stechen() == null ? null : m.stechen() + ".", (i + 1) + ".");
            jdbc.update("UPDATE liga_mannschaft SET stechen = ? WHERE id = ?", i + 1, m.id());
        }
        return uebersicht(id);
    }

    private static List<Integer> ohneStechen(LigaLeser.Stand s, List<Long> reihenfolge) {
        List<Mannschaft> ohne = s.mannschaften().stream().map(m -> reihenfolge.contains(m.id()) ? new Mannschaft(m.id(), m.name(), m.vereinId(), m.verein(),
                m.setzplatz(), m.nummer(), null, m.gestrichen(), m.ausfaelle(), m.ausschluss(), m.meldungen()) : m).toList();
        return new LigaLeser.Stand(s.kopf(), ohne, s.tage(), s.begegnungen(), s.abzuege()).rechne(s.tage().size()).stream()
                .filter(z -> reihenfolge.contains(z.id())).map(Ligatabelle.Zeile::platz).distinct().toList();
    }

    // ------------------------------------------------------------------ Abschluss

    /**
     * Schließt die Saison ab. Fehlen Wettkampftage, gilt die Tabelle nur, wenn mindestens zwei vollständig sind, sonst ist
     * die Saison gestrichen (RSB 3.16).
     */
    public Uebersicht abschliessen(long id, boolean abbruch) {
        LigaLeser.Stand s = offen(id);
        long fertig = s.tage().stream().filter(Tag::fertig).count();
        Abschluss neu;
        if (fertig == s.tage().size()) neu = Abschluss.REGULAER;
        else if (!abbruch) {
            throw new IllegalArgumentException("Es sind erst " + fertig + " von " + s.tage().size() + " Wettkampftagen vollständig. Wird die Saison abgebrochen?");
        } else neu = fertig >= Ligaregel.TAGE_FUER_ABSCHLUSS ? Abschluss.ABBRUCH : Abschluss.GESTRICHEN;
        jdbc.update("UPDATE liga SET abschluss = ? WHERE id = ?", neu.name(), id);
        schreibe(id, s.kopf().name(), "Saison", "läuft", neu == Abschluss.REGULAER ? "abgeschlossen" : neu == Abschluss.ABBRUCH ? "abgebrochen, Tabelle gilt" : "abgebrochen und gestrichen");
        return uebersicht(id);
    }

    public Uebersicht oeffnen(long id) {
        LigaLeser.Stand s = leser.lies(id);
        if (s.kopf().abschluss() == null) return uebersicht(id);
        Begruendungspflicht.verlange("Die Saison ist abgeschlossen.", Aenderungskontext.aktuell().grund());
        jdbc.update("UPDATE liga SET abschluss = NULL WHERE id = ?", id);
        schreibe(id, s.kopf().name(), "Saison", "abgeschlossen", "wieder geöffnet");
        return uebersicht(id);
    }

    /** Löscht eine Liga mit allen Ergebnissen, vorher entsteht eine Sicherung. Schützen, Vereine und Protokoll bleiben. */
    public String loeschen(long id) {
        LigaLeser.Stand s = leser.lies(id);
        if (s.kopf().abschluss() == null && s.begegnungen().stream().anyMatch(b -> b.stand().fertig() || !b.saetze().isEmpty())) {
            throw new IllegalArgumentException("Diese Liga hat Ergebnisse und ist noch nicht abgeschlossen. Bitte zuerst die Saison abschließen.");
        }
        String datei = sicherung.vorher("vor-loeschen-liga", "Vor dem Löschen");
        jdbc.update("DELETE FROM liga_aufstellung WHERE begegnung_id IN (SELECT b.id FROM liga_begegnung b JOIN liga_tag t ON t.id = b.tag_id WHERE t.liga_id = ?)", id);
        jdbc.update("DELETE FROM liga WHERE id = ?", id);
        schreibe(id, s.kopf().name(), "Liga", "vorhanden", "gelöscht");
        return datei;
    }

    // ------------------------------------------------------------------ Hilfen

    private LigaLeser.Stand offen(long id) {
        LigaLeser.Stand s = leser.lies(id);
        pruefeOffen(s);
        return s;
    }

    static void pruefeOffen(LigaLeser.Stand s) {
        if (s.kopf().abschluss() != null) throw new IllegalArgumentException("Die Saison ist abgeschlossen. Zum Ändern bitte zuerst wieder öffnen.");
    }

    private void schreibe(long id, String betrifft, String feld, Object alt, Object neu) {
        protokoll.schreibe(StammProtokoll.Art.LIGA, id, betrifft, feld, alt, neu, Aenderungskontext.aktuell().grund());
    }

    private static String ja(boolean b) {
        return b ? "ja" : "nein";
    }

    private static String leer(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
