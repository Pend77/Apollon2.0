package de.apollon.domain.altdaten;

import de.apollon.domain.altdaten.Altmeldung.Bereich;
import de.apollon.domain.model.Ebene;
import de.apollon.domain.model.Ergebnis;
import de.apollon.domain.model.Turniertyp;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Das Turnier, das gerade im alten Apollon steht (14 M15): Startgruppen {@code eGruppe1} bis {@code eGruppe6} mit
 * Ergebnissen, dazu Mannschaften, Titel und Startzeiten.
 *
 * @param vorschlag   Angaben aus freiem Text, das Büro bestätigt sie
 * @param distanzen   Durchgänge je Startgruppe
 * @param startgruppen Nummer lückenlos ab 1 bis zur letzten belegten Gruppe
 * @param ohneKomma   Namen ohne „Nachname, Vorname“, diese Teilnehmer fehlen, bis das Büro sie ergänzt
 * @param hindernis   warum sich das Turnier so nicht übernehmen lässt, null = geht
 */
public record Altturnier(Vorschlag vorschlag, Turniertyp typ, int distanzen, List<Startgruppe> startgruppen,
                         List<Starter> starter, List<Team> teams, List<String> ohneKomma, String hindernis) {

    /** @param ebene null = keine Meisterschaft */
    public record Vorschlag(String name, String ort, String veranstalter, LocalDate datum, Ebene ebene) {
    }

    public record Startgruppe(int nummer, LocalDate datum, LocalTime uhrzeit) {
    }

    /**
     * @param ergebnisse  je Durchgang in der Reihenfolge der Zähler von Apollon Neu, leer = nicht angetreten
     * @param alteSumme   Summe, wie sie im alten Apollon steht, die Zähler dort in alter Reihenfolge und Bedeutung
     * @param gleich      Wert aus Stechen oder Los, nur für den Bericht
     * @param verzicht    für die nächste Meisterschaft im Einzel abgemeldet (Handbuch 18.3)
     * @param vorleistung Meldeergebnis der unteren Meisterschaft, null ohne
     */
    public record Starter(int gruppe, String startnummer, int scheibe, char position, Altperson person, int klassennummer,
                          Altklasse klasse, List<Ergebnis> ergebnisse, Ergebnis alteSumme, double gleich,
                          boolean verzicht, Integer vorleistung) {

        public Ergebnis summe() {
            return ergebnisse.stream().reduce(Ergebnis.NULL, Ergebnis::plus);
        }

        public boolean angetreten() {
            return !ergebnisse.isEmpty();
        }
    }

    /** @param alteRinge Ringe der Mannschaft im alten Apollon, 0 = keine Wertung */
    public record Team(String name, Altklasse klasse, List<Starter> mitglieder, int alteRinge) {
    }

    private static final int GRUPPEN = 6;
    private static final int DURCHGAENGE = 4;
    private static final Pattern STARTNUMMER = Pattern.compile("0*(\\d{1,3})\\s*([A-Fa-f])");

    /** Turniertyp der Datei, leer wenn er fehlt. */
    public static java.util.Optional<Turniertyp> typ(Altbestand b) {
        return b.tabelle("Turnier_Typ").stream().findFirst().flatMap(z -> Altklasse.typ(z.text("Turnier_typ")));
    }

    /**
     * @param typ   Runde, die das Büro bestätigt hat
     * @param namen vom Büro ergänzte Namen, Text der Datei zu „Nachname, Vorname“
     * @return null, wenn kein Teilnehmer in der Datei steht
     */
    public static Altturnier lies(Altbestand b, Turniertyp typ, Map<String, String> namen, List<Altmeldung> meldungen) {
        Map<Integer, List<Altzeile>> gruppen = gruppen(b, meldungen);
        if (gruppen.isEmpty()) return null;

        int distanzen = Math.max(1, b.tabelle("Turnier_Typ").stream().findFirst().map(z -> z.zahl("Anz_durchgang")).orElse(0));
        for (int d = 1; d <= DURCHGAENGE; d++) {
            int n = d;
            if (gruppen.values().stream().flatMap(List::stream).anyMatch(z -> z.zahl("Ring" + n) > 0)) distanzen = Math.max(distanzen, d);
        }
        String hindernis = distanzen > typ.maxDistanzen()
                ? "Das alte Turnier hat " + distanzen + " Durchgänge. " + Altrekorde.wo(typ) + " sind in Apollon Neu höchstens "
                + typ.maxDistanzen() + " möglich. Stimmt die Runde?" : null;

        Vorschlag vorschlag = vorschlag(b, typ, meldungen);
        List<Startgruppe> plan = new ArrayList<>();
        Map<Integer, String> zeiten = new HashMap<>();
        b.tabelle("Startzeit_durch").forEach(z -> zeiten.put(z.zahl("Gruppe"), z.text("Startzeit_d")));
        int letzte = gruppen.keySet().stream().mapToInt(Integer::intValue).max().orElse(1);
        for (int n = 1; n <= letzte; n++) {
            String text = zeiten.get(n);
            plan.add(new Startgruppe(n, Altdatum.tag(text).orElse(null), Altdatum.uhrzeit(text).orElse(null)));
            if (text != null && Altdatum.tag(text).isEmpty()) {
                meldungen.add(Altmeldung.hinweis(Bereich.TURNIER, "Startgruppe " + n + ": In „" + text + "“ steht kein lesbarer Tag. Es gilt der erste Turniertag."));
            }
        }

        List<String> ohneKomma = new ArrayList<>();
        Map<String, Starter> nachPlatz = new HashMap<>();
        List<Starter> starter = starter(b, typ, distanzen, gruppen, namen, ohneKomma, nachPlatz, meldungen);
        List<Team> teams = teams(b, nachPlatz, meldungen);
        return new Altturnier(vorschlag, typ, distanzen, plan, starter, teams, ohneKomma, hindernis);
    }

    /** Belegte Zeilen je Startgruppe. Leere Scheiben haben eine Startnummer, aber keinen Namen. */
    private static Map<Integer, List<Altzeile>> gruppen(Altbestand b, List<Altmeldung> meldungen) {
        Map<Integer, List<Altzeile>> out = new java.util.TreeMap<>();
        for (int n = 1; n <= GRUPPEN; n++) {
            List<Altzeile> z = b.tabelle("eGruppe" + n).stream().filter(x -> x.text("Name") != null).toList();
            if (!z.isEmpty()) out.put(n, z);
        }
        // Die Grundtabelle ist die gerade geladene Gruppe. Sie zählt nur, wenn die Gruppe selbst leer ist.
        Map<Integer, List<Altzeile>> geladen = new java.util.TreeMap<>();
        b.tabelle("Grundtabelle").stream().filter(x -> x.text("Name") != null && x.zahl("Gruppe") >= 1 && x.zahl("Gruppe") <= GRUPPEN)
                .forEach(x -> geladen.computeIfAbsent(x.zahl("Gruppe"), k -> new ArrayList<>()).add(x));
        geladen.forEach((n, zeilen) -> {
            if (!out.containsKey(n)) {
                out.put(n, zeilen);
                meldungen.add(Altmeldung.hinweis(Bereich.TURNIER, "Startgruppe " + n + " stand nur in der geladenen Gruppe und war nicht gespeichert. Sie wird von dort gelesen."));
            } else if (!werte(out.get(n)).equals(werte(zeilen))) {
                meldungen.add(Altmeldung.hinweis(Bereich.TURNIER, "Startgruppe " + n + ": Die geladene Gruppe weicht von der gespeicherten ab. Es gilt die gespeicherte."));
            }
        });
        return out;
    }

    private static TreeSet<String> werte(List<Altzeile> zeilen) {
        TreeSet<String> out = new TreeSet<>();
        zeilen.forEach(z -> out.add(z.text("Start_Nr") + "|" + z.text("Name") + "|" + z.zahl("Klasse") + "|" + z.zahl("GesSum")
                + "|" + z.zahl("ZehnG") + "|" + z.zahl("NeunG")));
        return out;
    }

    private static List<Starter> starter(Altbestand b, Turniertyp typ, int distanzen, Map<Integer, List<Altzeile>> gruppen,
                                         Map<String, String> namen, List<String> ohneKomma, Map<String, Starter> nachPlatz,
                                         List<Altmeldung> meldungen) {
        Map<Integer, String> klassen = Altrekorde.klassennamen(b);
        Map<String, Altzeile> zusatz = new HashMap<>();
        b.tabelle("Einzel_Zusatz").forEach(z -> zusatz.put(schluessel(z.zahl("Gruppe"), z.text("Start_Nr")), z));
        boolean ohneX = typ == Turniertyp.FREILUFT && zehnerOhneX(gruppen, meldungen);
        int achter = 0;
        List<Starter> out = new ArrayList<>();
        for (var g : gruppen.entrySet()) {
            for (Altzeile z : g.getValue()) {
                String roh = z.text("Name");
                String wo = roh + " (Startgruppe " + g.getKey() + ", " + z.text("Start_Nr") + ")";
                String[] t = Altperson.teile(namen.getOrDefault(roh, roh));
                if (t == null) {
                    if (!ohneKomma.contains(roh)) ohneKomma.add(roh);
                    continue;
                }
                int kl = z.zahl("Klasse");
                Altklasse k = Altklasse.zu(kl, klassen.get(kl)).filter(x -> x.art() == Altklasse.Art.EINZEL).orElse(null);
                if (k == null) {
                    meldungen.add(Altmeldung.fehlt(Bereich.TURNIER, wo + ": Die Klasse " + klassen.getOrDefault(kl, String.valueOf(kl)) + " gibt es in Apollon Neu nicht."));
                    continue;
                }
                Matcher platz = STARTNUMMER.matcher(z.text("Start_Nr") == null ? "" : z.text("Start_Nr"));
                if (!platz.matches()) {
                    meldungen.add(Altmeldung.fehlt(Bereich.TURNIER, wo + ": Die Startnummer ist nicht lesbar."));
                    continue;
                }
                Altzeile zu = zusatz.getOrDefault(schluessel(g.getKey(), z.text("Start_Nr")), new Altzeile(Map.of()));
                Altperson p = new Altperson(t[0], t[1], k.kennung().geschlecht(), k.kennung().bogenklasse(), zu.tag("Geb_Datum"),
                        Altperson.pass(zu.text("Pass_Nr"), roh, meldungen), z.text("Verein"), zu.nummer("VereinsNrV"), z.text("Land"));

                List<Ergebnis> e = new ArrayList<>();
                for (int d = 1; d <= distanzen; d++) {
                    e.add(werte(typ, ohneX, z.zahl("Ring" + d), z.zahl("Zehn" + d), z.zahl("Neun" + d)));
                    if (typ == Turniertyp.DREI_D) achter += z.zahl("Neun" + d);
                    int hoechstens = typ.pfeileProDistanz() * typ.schema().maxProPfeil();
                    if (z.zahl("Ring" + d) > hoechstens) {
                        meldungen.add(Altmeldung.hinweis(Bereich.TURNIER, wo + ": " + z.zahl("Ring" + d) + " Ringe im " + d + ". Durchgang, möglich sind " + hoechstens + ". Stimmt die Runde?"));
                    }
                }
                if (e.stream().allMatch(x -> x.ringe() == 0)) {
                    e.clear();
                    if (z.zahl("GesSum") == 0) meldungen.add(Altmeldung.hinweis(Bereich.TURNIER, wo + ": kein Ergebnis, kommt als abgemeldet mit und steht nicht in der Ergebnisliste."));
                }
                Ergebnis alt = new Ergebnis(z.zahl("GesSum"), z.zahl("ZehnG"), z.zahl("NeunG"));
                Starter s = new Starter(g.getKey(), z.text("Start_Nr"), Integer.parseInt(platz.group(1)),
                        Character.toUpperCase(platz.group(2).charAt(0)), p, kl, k, List.copyOf(e), alt, z.komma("Gleich"),
                        zu.text("Einzel_nein") != null, zu.zahl("Quali_Einzel") > 0 ? zu.zahl("Quali_Einzel") : null);
                if (nachPlatz.putIfAbsent(schluessel(g.getKey(), z.text("Start_Nr")), s) != null) {
                    meldungen.add(Altmeldung.fehlt(Bereich.TURNIER, wo + ": Der Startplatz ist in der Datei doppelt belegt."));
                    continue;
                }
                out.add(s);
                if (s.summe().ringe() != alt.ringe()) {
                    meldungen.add(Altmeldung.hinweis(Bereich.TURNIER, wo + ": Die Durchgänge ergeben " + s.summe().ringe() + " Ringe, im alten Apollon steht " + alt.ringe() + ". Es gelten die Durchgänge."));
                }
                if (s.gleich() != 0) {
                    meldungen.add(Altmeldung.hinweis(Bereich.TURNIER, wo + ": Im alten Apollon entschied Stechen oder Los (Wert " + kurz(s.gleich()) + "). Der Wert wird nicht übernommen."));
                }
                if (zu.text("Mann_nein") != null) {
                    meldungen.add(Altmeldung.hinweis(Bereich.TURNIER, wo + ": war mit der Mannschaft für die nächste Meisterschaft abgemeldet. Das merkt sich Apollon Neu nicht."));
                }
            }
        }
        if (achter > 0) {
            meldungen.add(Altmeldung.hinweis(Bereich.TURNIER, "3D: Das alte Apollon zählte nach den 11ern die 8er, Apollon Neu nach der Sportordnung die 10er. "
                    + "Die " + achter + " Achter werden nicht übernommen, der zweite Zähler bleibt 0."));
        }
        return out;
    }

    /**
     * Alt nach Neu: Halle 10 und 9, Feld 6 und 5 bleiben. Im Freien stehen im alten Apollon zuerst die X, dann die 10er
     * (Handbuch 11, „ZehnG: Zehner (Halle) oder Xer (Draußen)“), in Apollon Neu 10er mit X, dann X. 3D: 8er entfallen.
     */
    private static Ergebnis werte(Turniertyp typ, boolean ohneX, int ringe, int zehn, int neun) {
        return switch (typ) {
            case HALLE, FELD -> new Ergebnis(ringe, zehn, neun);
            case FREILUFT -> new Ergebnis(ringe, ohneX ? neun + zehn : neun, zehn);
            case DREI_D -> new Ergebnis(ringe, zehn, 0);
        };
    }

    /**
     * Ob die 10er im alten Apollon die X schon enthalten, steht nirgends. Hat jemand mehr X als 10er, enthalten sie sie
     * nicht. Für die Plätze ist beides gleich, nur die angezeigte Zahl ändert sich.
     */
    private static boolean zehnerOhneX(Map<Integer, List<Altzeile>> gruppen, List<Altmeldung> meldungen) {
        boolean ohne = gruppen.values().stream().flatMap(List::stream).anyMatch(z -> {
            for (int d = 1; d <= DURCHGAENGE; d++) if (z.zahl("Zehn" + d) > z.zahl("Neun" + d)) return true;
            return false;
        });
        if (ohne) {
            meldungen.add(Altmeldung.hinweis(Bereich.TURNIER, "In der Datei zählen die 10er ohne die X, denn manche Schützen haben mehr X als 10er. Apollon Neu zählt sie nach der Sportordnung mit, die Zahl der 10er ist darum höher."));
        }
        return ohne;
    }

    private static List<Team> teams(Altbestand b, Map<String, Starter> nachPlatz, List<Altmeldung> meldungen) {
        Map<Integer, String> klassen = Altrekorde.klassennamen(b);
        List<Team> out = new ArrayList<>();
        TreeSet<String> gesehen = new TreeSet<>();
        // Zuletzt die Tabelle der geladenen Gruppe, was dort noch einmal steht, zählt nicht doppelt
        List<String> tabellen = new ArrayList<>();
        for (int n = 1; n <= GRUPPEN; n++) tabellen.add("mGruppe" + n);
        tabellen.add("MannschaftsTabelle");
        for (String tabelle : tabellen) {
            int gruppe = tabelle.startsWith("mGruppe") ? tabelle.charAt(7) - '0' : 0;
            for (Altzeile z : b.tabelle(tabelle)) {
                String name = z.text("Mannschaft");
                if (name == null) continue;
                List<Starter> mitglieder = new ArrayList<>();
                List<String> fehlen = new ArrayList<>();
                TreeSet<String> plaetze = new TreeSet<>();
                for (int i = 1; i <= 4; i++) {
                    if (z.text("Start_Nr" + i) == null) continue;
                    int g = z.zahl("Gruppe" + i) > 0 ? z.zahl("Gruppe" + i) : gruppe;
                    String s = schluessel(g, z.text("Start_Nr" + i));
                    plaetze.add(s);
                    if (nachPlatz.containsKey(s)) mitglieder.add(nachPlatz.get(s));
                    else fehlen.add(z.text("Teiln" + i) == null ? z.text("Start_Nr" + i) : z.text("Teiln" + i));
                }
                int kl = z.zahl("Mklasse");
                if (!gesehen.add(name + "|" + kl + "|" + plaetze)) continue;
                String wer = "Mannschaft „" + name + "“";
                Altklasse k = Altklasse.zu(kl, klassen.get(kl)).orElse(null);
                if (k == null) {
                    meldungen.add(Altmeldung.fehlt(Bereich.TURNIER, wer + ": Die Klasse " + klassen.getOrDefault(kl, String.valueOf(kl)) + " gibt es in Apollon Neu nicht."));
                    continue;
                }
                if (!fehlen.isEmpty() || mitglieder.isEmpty()) {
                    meldungen.add(Altmeldung.fehlt(Bereich.TURNIER, wer + ": " + (mitglieder.isEmpty() && fehlen.isEmpty() ? "Es ist kein Schütze eingetragen."
                            : "Nicht alle Schützen kommen mit (" + String.join(", ", fehlen) + ").")));
                    continue;
                }
                if (k.art() == Altklasse.Art.MIXED && mitglieder.size() != 2) {
                    meldungen.add(Altmeldung.fehlt(Bereich.TURNIER, wer + ": Ein Mixed-Team braucht genau 2 Schützen, eingetragen sind " + mitglieder.size() + "."));
                    continue;
                }
                out.add(new Team(name, k, mitglieder, z.zahl("MGesSum")));
            }
        }
        return out;
    }

    /** Name, Ort und Datum stehen in vier freien Titelzeilen, z. B. „Berlin, 06. - 08. März 2026“. */
    private static Vorschlag vorschlag(Altbestand b, Turniertyp typ, List<Altmeldung> meldungen) {
        Altzeile leer = new Altzeile(Map.of());
        Altzeile gesamt = b.tabelle("TitelG").stream().findFirst().orElse(leer);
        Altzeile t = gesamt.text("Titel_2") == null && gesamt.text("Titel_1") == null ? b.tabelle("Titel1").stream().findFirst().orElse(leer) : gesamt;
        LocalDate ausTitel = Altdatum.tag(t.text("Titel_4")).orElse(null);
        LocalDate datum = b.tabelle("Startzeit_durch").stream().map(z -> Altdatum.tag(z.text("Startzeit_d")).orElse(null))
                .filter(java.util.Objects::nonNull).min(Comparator.naturalOrder()).orElse(ausTitel);
        if (datum != null && ausTitel != null && datum.getYear() != ausTitel.getYear()) {
            meldungen.add(Altmeldung.hinweis(Bereich.TURNIER, "Im Titel steht das Jahr " + ausTitel.getYear() + ", bei den Startzeiten " + datum.getYear() + ". Bitte das Datum prüfen."));
        }
        String alles = String.join(" ", t.werte().values()).toLowerCase(Locale.GERMAN);
        if (typ != Turniertyp.HALLE && alles.contains("halle")) {
            meldungen.add(Altmeldung.hinweis(Bereich.TURNIER, "Im Titel steht „Halle“, eingestellt ist aber „" + typ.bezeichnung() + "“. Bitte die Runde prüfen."));
        }
        String ort = t.text("Titel_4");
        if (ort != null) {
            int komma = ort.indexOf(',');
            ort = komma > 0 ? ort.substring(0, komma).trim() : ausTitel == null ? ort : null;
        }
        String name = t.text("Titel_2");
        if (name != null && datum != null && !name.contains(String.valueOf(datum.getYear()))) name += " " + datum.getYear();
        return new Vorschlag(name, ort, t.text("Titel_1"), datum, ebene(alles));
    }

    private static Ebene ebene(String titel) {
        if (titel.contains("deutsche meisterschaft")) return Ebene.DEUTSCH;
        if (titel.contains("landesmeisterschaft") || titel.contains("landesverbandsmeisterschaft")) return Ebene.LAND;
        if (titel.contains("bezirksmeisterschaft") || titel.contains("gaumeisterschaft")) return Ebene.BEZIRK;
        if (titel.contains("kreismeisterschaft")) return Ebene.KREIS;
        if (titel.contains("vereinsmeisterschaft")) return Ebene.VEREIN;
        return null;
    }

    /** „05A“ und „5A“ sind derselbe Platz. */
    private static String schluessel(int gruppe, String startnummer) {
        return gruppe + "|" + (startnummer == null ? "" : startnummer.replaceFirst("^0+", "").toUpperCase(Locale.ROOT));
    }

    private static String kurz(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d).replace('.', ',');
    }
}
