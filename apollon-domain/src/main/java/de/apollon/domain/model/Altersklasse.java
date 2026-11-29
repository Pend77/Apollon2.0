package de.apollon.domain.model;

/**
 * Altersklassen und Klassennummern nach DSB SpO 6.1.2 (Stand 01.01.2027).
 * Schüler C ist keine nationale Klasse (nur unterhalb der Landesebene). Die Nummern 24/25 sind frei gewählt,
 * weil Apollon eindeutige Klassennummern verlangt. Schüler B wird nur bis zur Landesmeisterschaft geschossen.
 */
public enum Altersklasse {
    HERREN("Herren", "Damen", 10, 11, 21, 49),
    MASTER("Master", "Master weiblich", 12, 13, 50, 65),
    SENIOREN("Senioren", "Seniorinnen", 14, 15, 66, 200),
    SCHUELER_A("Schüler A", "Schülerinnen A", 20, 21, 13, 14),
    SCHUELER_B("Schüler B", "Schülerinnen B", 22, 23, 11, 12),
    SCHUELER_C("Schüler C", "Schülerinnen C", 24, 25, 0, 10),
    JUGEND("Jugend", "Jugend weiblich", 30, 31, 15, 17),
    JUNIOREN("Junioren", "Junioren weiblich", 40, 41, 18, 20);

    private final String nameM;
    private final String nameW;
    private final int nummerM;
    private final int nummerW;
    private final int vonAlter;
    private final int bisAlter;

    Altersklasse(String nameM, String nameW, int nummerM, int nummerW, int vonAlter, int bisAlter) {
        this.nameM = nameM;
        this.nameW = nameW;
        this.nummerM = nummerM;
        this.nummerW = nummerW;
        this.vonAlter = vonAlter;
        this.bisAlter = bisAlter;
    }

    public String bezeichnung(Geschlecht g) { return g == Geschlecht.WEIBLICH ? nameW : nameM; }
    public int nummer(Geschlecht g) { return g == Geschlecht.WEIBLICH ? nummerW : nummerM; }
    public int vonAlter() { return vonAlter; }
    public int bisAlter() { return bisAlter; }
    public boolean passt(int alter) { return alter >= vonAlter && alter <= bisAlter; }

    /** false für Klassen, die die SpO auf nationaler Ebene nicht kennt. */
    public boolean national() { return this != SCHUELER_C; }

    /** Schüler B und C schießen standardmäßig gemischt. */
    public boolean standardGemischt() { return this == SCHUELER_B || this == SCHUELER_C; }
}
