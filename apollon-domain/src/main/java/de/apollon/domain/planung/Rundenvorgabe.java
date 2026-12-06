package de.apollon.domain.planung;

import de.apollon.domain.model.Altersklasse;
import de.apollon.domain.model.Bogenart;
import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.model.Wertungsschema;
import de.apollon.domain.planung.Wettkampfvorgabe.Auflage;
import de.apollon.domain.regelwerk.Eingabeart;
import de.apollon.domain.regelwerk.Gleichstandsregel;
import de.apollon.domain.wertung.Zonenwertung;

import java.util.ArrayList;
import java.util.List;

/**
 * Was ein Schütze in einer Distanz (in der Oberfläche "Durchgang") schießt: Pfeilzahl, Zahl der Distanzen,
 * Pfeile je Passe und die erlaubten Pfeilwerte. Hängt an Klasse und Auflage, nicht nur am Turniertyp.
 *
 * <table>
 *   <tr><th>Typ</th><th>Pfeile je Distanz</th><th>Distanzen</th><th>je Passe</th><th>Quelle</th></tr>
 *   <tr><td>Halle</td><td>30</td><td>2 (Schüler C 1)</td><td>3</td><td>SpO 6.4.1.2.1</td></tr>
 *   <tr><td>Im Freien</td><td>36</td><td>2 (Schüler C 1)</td><td>6</td><td>SpO 6.5.1.2.1</td></tr>
 *   <tr><td>Feld</td><td>36 (12 Scheiben zu 3)</td><td>2 (bekannt, unbekannt)</td><td>3</td><td>SpO 6.6.2</td></tr>
 *   <tr><td>3D</td><td>24 (12 Ziele zu 2)</td><td>2</td><td>2</td><td>SpO 6.7.2</td></tr>
 * </table>
 * Die Aufteilung von 3D in zwei Runden zu 12 Zielen ist eine Festlegung von Apollon, die SpO nennt nur 24 Ziele.
 *
 * @param auflage     tatsächlich geschossene Auflage, null bei Feld und 3D
 * @param schema      Wertungsschema der SpO, nur beim DSB gesetzt (für die Plausibilität), sonst null
 * @param gleichstand welche Zähler gezählt werden und wie sie entscheiden (07 Aufgabe B3)
 * @param eingabeart  Pfeilwerte oder Treffer nach Pfeil (07 Aufgabe B3.3)
 * @param zonen       bei Treffer nach Pfeil die Zonentabelle je Distanz, die letzte gilt für alle weiteren.
 *                    Sonst leer
 * @param jeDistanz   abweichende Vorgaben je Distanz (ab 1, die letzte gilt für alle weiteren), z. B. DBSV FeWa:
 *                    erst Feldziele mit Pfeilwerten, dann Waldziele mit Treffer nach Pfeil. Leer, wenn alle
 *                    Distanzen gleich sind. Die Felder dieses Records gelten dann für die erste Distanz
 */
public record Rundenvorgabe(int pfeileProDistanz, int distanzen, int pfeileProPasse, List<String> werte,
                            Wertungsschema schema, Auflage auflage, Gleichstandsregel gleichstand,
                            Eingabeart eingabeart, List<Zonenwertung> zonen, List<Rundenvorgabe> jeDistanz) {

    public Rundenvorgabe(int pfeileProDistanz, int distanzen, int pfeileProPasse, List<String> werte,
                         Wertungsschema schema, Auflage auflage, Gleichstandsregel gleichstand,
                         Eingabeart eingabeart, List<Zonenwertung> zonen) {
        this(pfeileProDistanz, distanzen, pfeileProPasse, werte, schema, auflage, gleichstand, eingabeart, zonen, List.of());
    }

    /**
     * Distanzen mit unterschiedlichen Vorgaben. Die erste bestimmt die Felder des Ergebnisses, alle tragen dieselbe
     * Gleichstandsregel.
     */
    public static Rundenvorgabe jeDistanz(int distanzen, List<Rundenvorgabe> vorgaben) {
        Rundenvorgabe e = vorgaben.get(0);
        return new Rundenvorgabe(e.pfeileProDistanz, distanzen, e.pfeileProPasse, e.werte, e.schema, e.auflage,
                e.gleichstand, e.eingabeart, e.zonen, vorgaben);
    }

    /** Vorgabe einer Distanz (ab 1). Ohne abweichende Vorgaben dieselbe. */
    public Rundenvorgabe distanz(int distanz) {
        if (jeDistanz.isEmpty()) return this;
        Rundenvorgabe d = jeDistanz.get(Math.min(Math.max(distanz, 1), jeDistanz.size()) - 1);
        return new Rundenvorgabe(d.pfeileProDistanz, distanzen, d.pfeileProPasse, d.werte, d.schema, d.auflage,
                d.gleichstand, d.eingabeart, d.zonen, List.of());
    }

    public Rundenvorgabe {
        werte = List.copyOf(werte);
        zonen = List.copyOf(zonen);
        jeDistanz = List.copyOf(jeDistanz);
        if (eingabeart == Eingabeart.TREFFER_NACH_PFEIL && zonen.isEmpty()) {
            throw new IllegalArgumentException("Treffer nach Pfeil braucht eine Zonentabelle");
        }
    }

    /** Rundenvorgabe mit Pfeilwerten nach einem Wertungsschema der SpO (DSB). */
    public Rundenvorgabe(int pfeileProDistanz, int distanzen, int pfeileProPasse, List<String> werte,
                         Wertungsschema schema, Auflage auflage) {
        this(pfeileProDistanz, distanzen, pfeileProPasse, werte, schema, auflage, Gleichstandsregel.aus(schema),
                Eingabeart.PFEILWERTE, List.of());
    }

    public static Rundenvorgabe fuer(Turniertyp typ, int turnierDistanzen, Bogenart bogen, Altersklasse ak,
                                     boolean meisterschaft, Auflage auflage) {
        int distanzen = turnierDistanzen;
        Auflage a = null;
        if (typ == Turniertyp.HALLE || typ == Turniertyp.FREILUFT) {
            Wettkampfvorgabe v = Wettkampfvorgabe.fuer(typ, bogen, ak, meisterschaft).mitAuflage(auflage);
            a = v.auflage();
            // Klassen mit weniger Pfeilen (Schüler C, SpO 6.4.1.2.1 und 6.5.1.2.1) schießen weniger Distanzen
            distanzen = Math.max(1, Math.min(turnierDistanzen, v.pfeileGesamt() / typ.pfeileProDistanz()));
        }
        return new Rundenvorgabe(typ.pfeileProDistanz(), distanzen, typ.pfeileProPasse(), werte(typ, a), typ.schema(), a);
    }

    /**
     * Erlaubte Pfeilwerte in der Reihenfolge der Tastatur, zuletzt M (Fehlschuss).
     * <ul>
     *   <li>Halle 40, 60, 80 cm: 10 bis 1 (SpO 6.3.6.1)</li>
     *   <li>Vertikale Dreifachauflage und 60-cm-Spot: 10 bis 6 (SpO 6.4.1.2.1 bis 6.4.1.2.3). Las Vegas ist in der
     *       SpO ohne Ringangabe, angenommen wie die vertikale Dreifachauflage.</li>
     *   <li>Im Freien 122 und 80 cm: X, 10 bis 1. 80-cm-6-Ring: X, 10 bis 5 (SpO 6.5.1.2.1). 80-cm-Spots ohne
     *       Ringangabe in der SpO, angenommen wie 6-Ring.</li>
     *   <li>Feld 6 bis 1 (SpO 6.6.1.3), 3D 11, 10, 8, 5 (SpO 6.7.7.2)</li>
     * </ul>
     */
    static List<String> werte(Turniertyp typ, Auflage a) {
        List<String> w = new ArrayList<>();
        switch (typ) {
            case HALLE -> bis(w, 10, a == Auflage.DREIFACH_VERTIKAL || a == Auflage.LAS_VEGAS || a == Auflage.CM60_SPOT ? 6 : 1);
            case FREILUFT -> {
                w.add("X");
                bis(w, 10, a == Auflage.CM80_6RING || a == Auflage.CM80_SPOTS ? 5 : 1);
            }
            case FELD -> bis(w, 6, 1);
            case DREI_D -> w.addAll(List.of("11", "10", "8", "5"));
        }
        w.add("M");
        return List.copyOf(w);
    }

    private static void bis(List<String> w, int von, int bis) {
        for (int i = von; i >= bis; i--) w.add(String.valueOf(i));
    }

    /** Zonentabelle einer Distanz (ab 1) oder null bei Pfeilwerten. */
    public Zonenwertung zonen(int distanz) {
        if (!jeDistanz.isEmpty()) return distanz(distanz).zonen(1);
        if (zonen.isEmpty()) return null;
        return zonen.get(Math.min(Math.max(distanz, 1), zonen.size()) - 1);
    }

    /** Höchster Wert eines Pfeils bzw. eines Ziels über alle Distanzen. */
    public int maxProPfeil() {
        if (!jeDistanz.isEmpty()) return jeDistanz.stream().mapToInt(Rundenvorgabe::maxProPfeil).max().orElse(0);
        return werte.stream().mapToInt(de.apollon.domain.wertung.Pfeilwertung::ringe).max().orElse(0);
    }

    /**
     * Höchstes mögliches Ergebnis über alle Distanzen: höchster Wert je Pfeil (bei „Treffer nach Pfeil“ je Ziel) mal
     * Zahl der Pfeile. Grenze für die Prüfung von Limitzahlen (07 I1 Punkt 5, „Ringe im erlaubten Bereich“).
     */
    public int hoechstmoeglich() {
        if (!jeDistanz.isEmpty()) {
            int s = 0;
            for (int d = 1; d <= distanzen; d++) s += distanz(d).maxProPfeil() * distanz(d).pfeileProDistanz;
            return s;
        }
        return maxProPfeil() * pfeileGesamt();
    }

    /** Pfeile für das ganze Turnier. */
    public int pfeileGesamt() {
        if (!jeDistanz.isEmpty()) {
            int s = 0;
            for (int d = 1; d <= distanzen; d++) s += distanz(d).pfeileProDistanz;
            return s;
        }
        return pfeileProDistanz * distanzen;
    }
}
