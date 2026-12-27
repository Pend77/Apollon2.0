package de.apollon.server.druck;

import de.apollon.server.turnier.Durchgang;
import de.apollon.server.turnier.Turnier;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Texte, die alle Drucksachen gleich schreiben. */
final class Druckzeiten {

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("EEEE, dd.MM.yyyy", Locale.GERMAN);
    static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter UHR = DateTimeFormatter.ofPattern("HH:mm");

    private Druckzeiten() {
    }

    static String wann(Durchgang d, Turnier t) {
        return wann(d.getDatum() == null ? t.getDatum() : d.getDatum(), d.getStartzeit());
    }

    /** „Freitag, 15.01.2027, 18:00 Uhr“ */
    static String wann(LocalDate datum, LocalDateTime startzeit) {
        return (datum == null ? "" : TAG.format(datum)) + (startzeit == null ? "" : ", " + UHR.format(startzeit) + " Uhr");
    }

    /** „12,50 €“ */
    static String euro(BigDecimal betrag) {
        NumberFormat f = NumberFormat.getNumberInstance(Locale.GERMANY);
        f.setMinimumFractionDigits(2);
        f.setMaximumFractionDigits(2);
        return f.format(betrag == null ? BigDecimal.ZERO : betrag) + " €";
    }
}
