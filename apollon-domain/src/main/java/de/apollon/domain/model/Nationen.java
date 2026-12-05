package de.apollon.domain.model;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Länderkürzel für internationale Turniere (07 Aufgabe C5). Im Sport gilt das Kürzel des IOC (GER, SUI, NED), die
 * Flaggen sind nach ISO 3166 benannt (de, ch, nl). Diese Tabelle ordnet beide zu. Chinesisch Taipeh startet nicht
 * unter der Landesflagge und hat deshalb keine Flagge, nur das Kürzel.
 */
public final class Nationen {

    /**
     * @param ioc  Kürzel nach IOC, z. B. GER
     * @param iso  Kürzel nach ISO 3166 in Kleinbuchstaben, Dateiname der Flagge, null = ohne Flagge
     * @param name deutscher Name
     */
    public record Nation(String ioc, String iso, String name) {
    }

    private static final Map<String, Nation> TABELLE = new LinkedHashMap<>();

    private static void n(String ioc, String iso, String name) {
        TABELLE.put(ioc, new Nation(ioc, iso, name));
    }

    static {
        // Europa
        n("ALB", "al", "Albanien"); n("AND", "ad", "Andorra"); n("ARM", "am", "Armenien"); n("AUT", "at", "Österreich");
        n("AZE", "az", "Aserbaidschan"); n("BEL", "be", "Belgien"); n("BIH", "ba", "Bosnien und Herzegowina");
        n("BLR", "by", "Belarus"); n("BUL", "bg", "Bulgarien"); n("CRO", "hr", "Kroatien"); n("CYP", "cy", "Zypern");
        n("CZE", "cz", "Tschechien"); n("DEN", "dk", "Dänemark"); n("ESP", "es", "Spanien"); n("EST", "ee", "Estland");
        n("FIN", "fi", "Finnland"); n("FRA", "fr", "Frankreich"); n("GBR", "gb", "Großbritannien"); n("GEO", "ge", "Georgien");
        n("GER", "de", "Deutschland"); n("GRE", "gr", "Griechenland"); n("HUN", "hu", "Ungarn"); n("IRL", "ie", "Irland");
        n("ISL", "is", "Island"); n("ISR", "il", "Israel"); n("ITA", "it", "Italien"); n("KOS", "xk", "Kosovo");
        n("LAT", "lv", "Lettland"); n("LIE", "li", "Liechtenstein"); n("LTU", "lt", "Litauen"); n("LUX", "lu", "Luxemburg");
        n("MDA", "md", "Moldau"); n("MKD", "mk", "Nordmazedonien"); n("MLT", "mt", "Malta"); n("MNE", "me", "Montenegro");
        n("MON", "mc", "Monaco"); n("NED", "nl", "Niederlande"); n("NOR", "no", "Norwegen"); n("POL", "pl", "Polen");
        n("POR", "pt", "Portugal"); n("ROU", "ro", "Rumänien"); n("RUS", "ru", "Russland"); n("SMR", "sm", "San Marino");
        n("SRB", "rs", "Serbien"); n("SLO", "si", "Slowenien"); n("SVK", "sk", "Slowakei"); n("SWE", "se", "Schweden");
        n("SUI", "ch", "Schweiz"); n("TUR", "tr", "Türkei"); n("UKR", "ua", "Ukraine");
        // Amerika
        n("ARG", "ar", "Argentinien"); n("BRA", "br", "Brasilien"); n("CAN", "ca", "Kanada"); n("CHI", "cl", "Chile");
        n("COL", "co", "Kolumbien"); n("CRC", "cr", "Costa Rica"); n("CUB", "cu", "Kuba"); n("DOM", "do", "Dominikanische Republik");
        n("ECU", "ec", "Ecuador"); n("ESA", "sv", "El Salvador"); n("GUA", "gt", "Guatemala"); n("MEX", "mx", "Mexiko");
        n("PAN", "pa", "Panama"); n("PER", "pe", "Peru"); n("PUR", "pr", "Puerto Rico"); n("URU", "uy", "Uruguay");
        n("USA", "us", "Vereinigte Staaten"); n("VEN", "ve", "Venezuela");
        // Asien
        n("BAN", "bd", "Bangladesch"); n("BHU", "bt", "Bhutan"); n("CHN", "cn", "China"); n("HKG", "hk", "Hongkong");
        n("INA", "id", "Indonesien"); n("IND", "in", "Indien"); n("IRI", "ir", "Iran"); n("IRQ", "iq", "Irak");
        n("JPN", "jp", "Japan"); n("KAZ", "kz", "Kasachstan"); n("KGZ", "kg", "Kirgisistan"); n("KOR", "kr", "Südkorea");
        n("KSA", "sa", "Saudi-Arabien"); n("MAS", "my", "Malaysia"); n("MGL", "mn", "Mongolei"); n("NEP", "np", "Nepal");
        n("PAK", "pk", "Pakistan"); n("PHI", "ph", "Philippinen"); n("PRK", "kp", "Nordkorea"); n("QAT", "qa", "Katar");
        n("SGP", "sg", "Singapur"); n("SRI", "lk", "Sri Lanka"); n("TJK", "tj", "Tadschikistan"); n("THA", "th", "Thailand");
        n("TPE", null, "Chinesisch Taipeh"); n("UAE", "ae", "Vereinigte Arabische Emirate"); n("UZB", "uz", "Usbekistan");
        n("VIE", "vn", "Vietnam");
        // Ozeanien
        n("AUS", "au", "Australien"); n("FIJ", "fj", "Fidschi"); n("NZL", "nz", "Neuseeland");
        // Afrika
        n("ALG", "dz", "Algerien"); n("CIV", "ci", "Elfenbeinküste"); n("CMR", "cm", "Kamerun"); n("EGY", "eg", "Ägypten");
        n("KEN", "ke", "Kenia"); n("MAR", "ma", "Marokko"); n("MRI", "mu", "Mauritius"); n("NAM", "na", "Namibia");
        n("NGR", "ng", "Nigeria"); n("RSA", "za", "Südafrika"); n("SEN", "sn", "Senegal"); n("TUN", "tn", "Tunesien");
        n("UGA", "ug", "Uganda"); n("ZIM", "zw", "Simbabwe");
    }

    private Nationen() {
    }

    /** Nation zu einem Kürzel nach IOC, Groß- und Kleinschreibung egal. Auch das ISO-Kürzel wird erkannt (DE, CH). */
    public static Optional<Nation> zu(String kuerzel) {
        if (kuerzel == null || kuerzel.isBlank()) return Optional.empty();
        String k = kuerzel.trim().toUpperCase(Locale.ROOT);
        Nation n = TABELLE.get(k);
        if (n != null) return Optional.of(n);
        String iso = k.toLowerCase(Locale.ROOT);
        return TABELLE.values().stream().filter(x -> iso.equals(x.iso())).findFirst();
    }

    /** Dateiname der Flagge (ISO) zu einem Kürzel nach IOC, null ohne Flagge. */
    public static String flagge(String ioc) {
        return zu(ioc).map(Nation::iso).orElse(null);
    }

    /** Alle Nationen, nach deutschem Namen sortiert. */
    public static List<Nation> alle() {
        return TABELLE.values().stream().sorted(Comparator.comparing(Nation::name, java.text.Collator.getInstance(Locale.GERMAN))).toList();
    }
}
