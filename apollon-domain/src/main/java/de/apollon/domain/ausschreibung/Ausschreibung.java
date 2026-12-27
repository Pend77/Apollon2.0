package de.apollon.domain.ausschreibung;

import de.apollon.domain.model.Ebene;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Baut aus den Angaben eines Turniers die Abschnitte einer Ausschreibung nach SpO 0.7.6.1 (11 L3). Text- und
 * Word-Datei schreiben dieselben Abschnitte, so bleiben beide gleich. Keine KI, alles aus festen Bausteinen.
 *
 * @param titel      z. B. „Ausschreibung Kreismeisterschaft Halle 2027“
 * @param abschnitte in dieser Reihenfolge
 * @param offen      Pflichtangaben, die fehlen. Im Text steht dort „noch offen“
 */
public record Ausschreibung(String titel, List<Abschnitt> abschnitte, List<String> offen) {

    /** Steht im Text, wo eine Pflichtangabe fehlt. */
    public static final String NOCH_OFFEN = "noch offen";

    /** Vorschlag für den Vorbehalt (SpO 0.7.6.1 Nr. 8). */
    public static final String VORBEHALT_VORSCHLAG = "Der Ausrichter behält sich Änderungen im Ablauf vor, wenn es "
            + "die Zahl der Meldungen oder die Lage am Wettkampftag erfordern. Änderungen werden allen gemeldeten Vereinen "
            + "rechtzeitig mitgeteilt.";

    /** Vorschlag für die Ehrung (SpO 0.7.6.1 Nr. 7). */
    public static final String AUSZEICHNUNG_VORSCHLAG = "Die drei Besten jeder Klasse und die drei besten Mannschaften "
            + "erhalten eine Urkunde.";

    /** Ein Abschnitt mit Überschrift und Zeilen. Eine Zeile ist ein Absatz. */
    public record Abschnitt(String ueberschrift, List<String> zeilen) {
        public Abschnitt {
            zeilen = List.copyOf(zeilen);
        }
    }

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter UHR = DateTimeFormatter.ofPattern("HH:mm");

    /** Wer angesprochen ist, wenn das Büro nichts einträgt. */
    public static String angesprochenVorschlag(boolean meisterschaft, Ebene ebene) {
        if (!meisterschaft || ebene == null) return "Alle interessierten Vereine";
        return switch (ebene) {
            case VEREIN -> "Alle Mitglieder des Vereins";
            case KREIS -> "Alle Vereine des Kreises";
            case BEZIRK -> "Alle Vereine des Bezirks";
            case LAND -> "Alle Vereine des Landesverbandes";
            case DEUTSCH -> "Alle Landesverbände";
        };
    }

    public static Ausschreibung baue(Ausschreibungsdaten d) {
        List<String> offen = new ArrayList<>();
        List<Abschnitt> a = new ArrayList<>();

        // 1. Ausschreibende Stelle
        List<String> stelle = new ArrayList<>();
        stelle.add(pflicht(d.ausrichter(), "Ausrichter", offen));
        stelle.add(pflicht(d.anschrift(), "Anschrift des Ausrichters", offen));
        if (leer(d.ansprechpartner())) offen.add("Ansprechpartner");
        stelle.add("Ansprechpartner: " + (leer(d.ansprechpartner()) ? NOCH_OFFEN : d.ansprechpartner().trim()));
        a.add(new Abschnitt("Ausrichter", stelle));

        // 2. Angesprochen
        a.add(new Abschnitt("Wer ist eingeladen?", List.of(leer(d.angesprochen())
                ? angesprochenVorschlag(d.meisterschaft(), d.ebene()) : d.angesprochen().trim())));

        // 3. Zeit und Ort
        List<String> zeit = new ArrayList<>();
        zeit.add("Datum: " + (d.datum() == null ? offen("Datum", offen) : tag(d.datum())));
        zeit.add("Ort: " + pflicht(d.ort(), "Ort", offen));
        zeit.add("Sportstätte: " + pflicht(d.sportstaette(), "Anschrift der Sportstätte", offen));
        for (Ausschreibungsdaten.Startgruppe s : d.startgruppen()) {
            StringBuilder sb = new StringBuilder(d.startgruppen().size() == 1 ? "Beginn: " : s.nummer() + ". Startgruppe: ");
            sb.append(s.datum() == null ? NOCH_OFFEN : tag(s.datum()));
            if (s.uhrzeit() != null) sb.append(", ").append(UHR.format(s.uhrzeit())).append(" Uhr");
            if (!s.klassen().isEmpty()) sb.append(" (").append(String.join(", ", s.klassen())).append(")");
            zeit.add(sb.toString());
        }
        a.add(new Abschnitt("Zeit und Ort", zeit));

        // 4. Wettbewerb, Schusszahl, Schießzeit, Scheiben, Klassen
        List<String> wb = new ArrayList<>();
        wb.add(d.runde() + ", " + d.durchgaenge() + (d.durchgaenge() == 1 ? " Durchgang" : " Durchgänge") + " zu je "
                + d.pfeileJeDurchgang() + " Pfeilen, " + (d.durchgaenge() * d.pfeileJeDurchgang()) + " Pfeile insgesamt.");
        if (d.pfeileJePasse() > 0) wb.add("Je Passe " + d.pfeileJePasse() + " Pfeile.");
        if (d.schiesszeit() != null) wb.add("Schießzeit: " + d.schiesszeit().text() + ".");
        // Klassen mit gleicher Entfernung und Auflage zusammen (11 L3 Punkt 6)
        Map<String, List<String>> gruppen = new LinkedHashMap<>();
        for (Ausschreibungsdaten.Klasse k : d.klassen()) {
            String schluessel = beschreibung(k);
            gruppen.computeIfAbsent(schluessel, x -> new ArrayList<>()).add(k.name());
        }
        if (gruppen.isEmpty()) wb.add("Klassen: " + offen("Klassen", offen));
        gruppen.forEach((s, namen) -> wb.add((s.isEmpty() ? "" : s + ": ") + String.join(", ", namen)));
        a.add(new Abschnitt("Wettbewerbe und Klassen", wb));

        // Plätze und Limit (11 L1)
        List<String> plaetze = new ArrayList<>();
        if (d.plaetzeGesamt() != null) {
            plaetze.add(d.plaetzeGesamt() + " Plätze" + (d.startgruppen().size() > 1 ? " in " + d.startgruppen().size() + " Startgruppen" : "") + ".");
            if (d.plaetzeJeKlasse()) {
                List<String> je = d.klassen().stream().filter(k -> k.plaetze() != null)
                        .map(k -> k.name() + " " + k.plaetze()).toList();
                if (!je.isEmpty()) plaetze.add("Plätze je Klasse: " + String.join(", ", je) + ".");
            }
        }
        List<String> limits = d.klassen().stream().filter(k -> k.limitRinge() != null)
                .map(k -> k.name() + " ab " + k.limitRinge() + " Ringen").toList();
        if (!limits.isEmpty()) plaetze.add("Startberechtigt: " + String.join(", ", limits) + ".");
        if (!plaetze.isEmpty()) a.add(new Abschnitt("Plätze", plaetze));

        // Finale (11 L2)
        if (d.finale()) {
            List<String> mit = d.klassen().stream().filter(k -> k.finalgroesse() > 0)
                    .map(k -> k.name() + " (höchstens " + k.finalgroesse() + ")").toList();
            a.add(new Abschnitt("Finale", List.of(mit.isEmpty() ? "Es gibt kein Finale."
                    : "Ein Finale schießen: " + String.join(", ", mit) + ".")));
        }
        if (!leer(d.mannschaften())) a.add(new Abschnitt("Mannschaften", List.of(d.mannschaften().trim())));

        // 5. Gebühren
        List<String> geld = new ArrayList<>();
        geld.add("Startgeld: " + (d.startgeld() == null ? offen("Startgeld", offen) : euro(d.startgeld())));
        BigDecimal einspruch = d.einspruchsgebuehr() != null ? d.einspruchsgebuehr() : d.einspruchsgebuehrVorgabe();
        geld.add("Einspruchsgebühr: " + (einspruch == null ? offen("Einspruchsgebühr", offen) : euro(einspruch)));
        geld.add("Ummeldegebühr: " + (d.ummeldegebuehr() == null ? offen("Ummeldegebühr", offen) : euro(d.ummeldegebuehr())));
        if (!leer(d.bankverbindung())) geld.add("Bankverbindung: " + d.bankverbindung().trim());
        a.add(new Abschnitt("Gebühren", geld));

        // 6. Meldeschluss
        List<String> meldung = new ArrayList<>();
        meldung.add("Meldeschluss: " + (d.meldeschluss() == null ? offen("Meldeschluss", offen)
                : wochentag(d.meldeschluss()) + ", " + tag(d.meldeschluss())) + ". Der Meldeschluss ist bindend.");
        if (!leer(d.meldeweg())) meldung.add("Meldeweg: " + d.meldeweg().trim());
        a.add(new Abschnitt("Meldung", meldung));

        // 7. Auszeichnung
        a.add(new Abschnitt("Auszeichnung und Ehrung", List.of(pflicht(d.auszeichnung(), "Auszeichnung und Ehrung", offen))));

        // 8. Vorbehalt
        a.add(new Abschnitt("Vorbehalt", List.of(leer(d.vorbehalt()) ? VORBEHALT_VORSCHLAG : d.vorbehalt().trim())));

        if (!leer(d.einladung())) a.add(new Abschnitt("Hinweise", List.of(d.einladung().trim())));

        // 9. Verweis auf die Sportordnung
        a.add(new Abschnitt("Regeln", List.of("Soweit diese Ausschreibung nichts anderes regelt, gilt "
                + (leer(d.regelverweis()) ? "das Regelwerk des Turniers" : d.regelverweis()) + ".")));

        return new Ausschreibung("Ausschreibung " + (leer(d.turniername()) ? NOCH_OFFEN : d.turniername().trim()), a,
                List.copyOf(offen));
    }

    private static String beschreibung(Ausschreibungsdaten.Klasse k) {
        String e = leer(k.entfernung()) ? "" : k.entfernung().trim();
        String f = leer(k.auflage()) ? "" : k.auflage().trim().toLowerCase(Locale.GERMAN).matches(".*(auflage|spot|scheibe).*")
                ? k.auflage().trim() : k.auflage().trim() + " Auflage";
        if (e.isEmpty()) return f;
        return f.isEmpty() ? e : e + ", " + f;
    }

    private static String pflicht(String wert, String name, List<String> offen) {
        return leer(wert) ? offen(name, offen) : wert.trim();
    }

    private static String offen(String name, List<String> offen) {
        offen.add(name);
        return NOCH_OFFEN;
    }

    private static boolean leer(String s) {
        return s == null || s.isBlank();
    }

    private static String tag(LocalDate d) {
        return TAG.format(d);
    }

    private static String wochentag(LocalDate d) {
        return d.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.GERMAN);
    }

    /** „12,50 Euro“, ganze Beträge ohne Nachkomma. */
    static String euro(BigDecimal b) {
        BigDecimal r = b.setScale(2, RoundingMode.HALF_UP);
        String s = r.stripTrailingZeros().scale() <= 0 ? r.toBigInteger().toString() : r.toPlainString().replace('.', ',');
        return s + " Euro";
    }
}
