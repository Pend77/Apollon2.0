package de.apollon.domain.regelwerk;

import de.apollon.domain.regelwerk.dsb.DsbRegelwerk;

/**
 * Nach welchem Regelwerk ein Turnier geschossen wird (07_Neue_Anforderungen Phase B, 04_Offene_Fragen Nr. 21).
 * Ein Turnier hat genau eines. Die Regeln liefert die {@link Regelwerksdefinition}.
 */
public enum Regelwerk {
    DSB("DSB (Sportordnung)", "Deutscher Schützenbund, Sportordnung 2027"),
    WA("World Archery", "Internationale Regeln von World Archery, Book 2 bis 4"),
    DBSV("DBSV", "Deutscher Bogensport-Verband, Wettkampfordnung 2026-1"),
    IFAA("IFAA (DFBV)", "Deutscher Feldbogen-Verband, Sportordnung September 2026, sonst IFAA Book of Rules");

    private final String bezeichnung;
    private final String beschreibung;

    Regelwerk(String bezeichnung, String beschreibung) {
        this.bezeichnung = bezeichnung;
        this.beschreibung = beschreibung;
    }

    public String bezeichnung() { return bezeichnung; }

    public String beschreibung() { return beschreibung; }

    /** true, wenn Apollon dieses Regelwerk schon kennt. */
    public boolean verfuegbar() {
        return this == DSB || this == WA || this == DBSV;
    }

    public Regelwerksdefinition definition() {
        return switch (this) {
            case DSB -> DsbRegelwerk.INSTANZ;
            case WA -> de.apollon.domain.regelwerk.wa.WaRegelwerk.INSTANZ;
            case DBSV -> de.apollon.domain.regelwerk.dbsv.DbsvRegelwerk.INSTANZ;
            default -> throw new IllegalArgumentException("Das Regelwerk " + bezeichnung + " kennt Apollon noch nicht.");
        };
    }
}
