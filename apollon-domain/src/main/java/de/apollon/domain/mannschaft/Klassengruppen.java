package de.apollon.domain.mannschaft;

import de.apollon.domain.klassen.Hoehermeldung;
import de.apollon.domain.model.Altersklasse;
import de.apollon.domain.model.Geschlecht;
import de.apollon.domain.planung.Wettkampfvorgabe;
import de.apollon.domain.regelwerk.Klassenkennung;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.domain.regelwerk.Regelwerksdefinition;
import de.apollon.domain.regelwerk.Runde;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Welche Klassen zusammen in einer Mannschaft schießen (14 Aufgabe M11, 04 Nr. 76). Jede Klasse gehört zu genau einer
 * Mannschaftsklasse, meist zu sich selbst. Das Einzelergebnis zählt immer in der eigenen Klasse, das
 * Mannschaftsergebnis in der Mannschaftsklasse (SpO 0.7.1.1).
 */
public final class Klassengruppen {

    /**
     * @param fehler  geht nach der gewählten Regel nicht, null = geht
     * @param hinweis geht, aber das Büro soll es wissen, sonst null
     */
    public record Pruefung(String fehler, String hinweis) {
    }

    private Klassengruppen() {
    }

    /**
     * Vorschlag für die angebotenen Klassen. Beim DSB wie in der Datei der DM 2026: Recurve Herren nimmt Junioren,
     * Recurve Senioren männlich und weiblich gemeinsam, Compound Herren nimmt Junioren, Master und Senioren, Blankbogen
     * Herren nimmt Junioren und Master, Damen ebenso. Jugend, Schüler und alles Übrige bleiben für sich. In anderen
     * Regelwerken gelten deren eigene Gruppen.
     */
    public static Map<Klassenkennung, Klassenkennung> vorschlag(Regelwerk rw, Runde runde, Collection<Klassenkennung> angeboten,
                                                                boolean meisterschaft) {
        Map<Klassenkennung, Klassenkennung> out = new LinkedHashMap<>();
        Map<String, Klassenkennung> erste = new LinkedHashMap<>();
        for (Klassenkennung k : angeboten) {
            Klassenkennung ziel;
            if (rw == Regelwerk.DSB) {
                ziel = dsb(k);
                if (!angeboten.contains(ziel)) ziel = k;
            } else {
                ziel = erste.computeIfAbsent(k.bogenklasse() + "|" + rw.definition().mannschaftsgruppe(runde, k, meisterschaft), x -> k);
            }
            out.put(k, ziel);
        }
        return out;
    }

    /** Gefragt wird nur beim DSB. In anderen Regelwerken stehen die Gruppen fest. */
    public static boolean waehlbar(Regelwerk rw) {
        return rw == Regelwerk.DSB;
    }

    /** Schlüssel einer Mannschaftsklasse für Speicherung und Oberfläche. Der Bogen ist immer der eigene. */
    public static String schluessel(Klassenkennung k) {
        return k.altersgruppe() + "|" + k.geschlecht();
    }

    /** Gegenstück zu {@link #schluessel}. Leer, wenn der Text nichts Bekanntes enthält. */
    public static Optional<Klassenkennung> vonSchluessel(String bogenklasse, String schluessel) {
        String[] t = schluessel == null ? new String[0] : schluessel.split("\\|");
        if (t.length != 2 || java.util.Arrays.stream(Geschlecht.values()).noneMatch(g -> g.name().equals(t[1]))) return Optional.empty();
        return Optional.of(new Klassenkennung(bogenklasse, t[0], Geschlecht.valueOf(t[1])));
    }

    /**
     * Ergänzt eine Auswahl aus W1: Was fehlt, nicht angeboten ist oder nach der Regel nicht geht, bekommt den Vorschlag.
     * Zeigt eine Klasse danach auf eine, die selbst woanders mitschießt, bleibt sie für sich.
     */
    public static Map<Klassenkennung, Klassenkennung> ergaenze(Regelwerk rw, Runde runde, Map<Klassenkennung, Klassenkennung> gewaehlt,
                                                               Collection<Klassenkennung> angeboten, boolean nachSpo, boolean meisterschaft) {
        Map<Klassenkennung, Klassenkennung> out = vorschlag(rw, runde, angeboten, meisterschaft);
        for (Klassenkennung k : angeboten) {
            Klassenkennung ziel = gewaehlt.get(k);
            if (ziel != null && angeboten.contains(ziel)
                    && pruefe(rw.definition(), runde, k, ziel, nachSpo, meisterschaft).fehler() == null) out.put(k, ziel);
        }
        for (Klassenkennung k : angeboten) {
            Klassenkennung ziel = out.get(k);
            if (!out.get(ziel).equals(ziel)) out.put(k, k);
        }
        return out;
    }

    /** Prüft eine ganze Auswahl vor dem Speichern. @return erster Grund, der dagegen spricht */
    public static Optional<String> pruefeAlle(Regelwerksdefinition regeln, Runde runde, Map<Klassenkennung, Klassenkennung> gruppen,
                                              boolean nachSpo, boolean meisterschaft) {
        for (var e : gruppen.entrySet()) {
            Klassenkennung ziel = e.getValue();
            String name = regeln.klasse(runde, e.getKey()).name();
            if (!gruppen.containsKey(ziel)) {
                return Optional.of("In welcher Mannschaft schießt " + name + "? Die gewählte Klasse gibt es in diesem Turnier nicht.");
            }
            if (!gruppen.get(ziel).equals(ziel)) {
                String in = regeln.klasse(runde, ziel).name();
                return Optional.of(name + " kann nicht in der Mannschaft " + in + " schießen, denn " + in + " schießt selbst in einer anderen mit.");
            }
            String fehler = pruefe(regeln, runde, e.getKey(), ziel, nachSpo, meisterschaft).fehler();
            if (fehler != null) return Optional.of(fehler);
        }
        return Optional.empty();
    }

    private static Klassenkennung dsb(Klassenkennung k) {
        if (k.geschlecht() == Geschlecht.GEMISCHT) return k;
        Altersklasse a = Altersklasse.valueOf(k.altersgruppe());
        Set<Altersklasse> zuHerren = switch (k.bogenklasse()) {
            case "RECURVE" -> Set.of(Altersklasse.JUNIOREN);
            case "COMPOUND" -> Set.of(Altersklasse.JUNIOREN, Altersklasse.MASTER, Altersklasse.SENIOREN);
            case "BLANKBOGEN" -> Set.of(Altersklasse.JUNIOREN, Altersklasse.MASTER);
            default -> Set.of();
        };
        if (zuHerren.contains(a)) return new Klassenkennung(k.bogenklasse(), Altersklasse.HERREN.name(), k.geschlecht());
        if (a == Altersklasse.SENIOREN && k.bogenklasse().equals("RECURVE")) {
            return new Klassenkennung(k.bogenklasse(), k.altersgruppe(), Geschlecht.MAENNLICH);
        }
        return k;
    }

    /**
     * Darf diese Klasse in der Mannschaft jener Klasse schießen?
     *
     * @param nachSpo true bei der Regel „Nach Sportordnung“. SpO 0.7.2.2 verlangt dieselbe Wettkampfklasse, 0.7.1.1 erlaubt
     *                den Start in einer leistungsstärkeren. Schüler und Jugend sind festgeschrieben. Frauen und Männer
     *                gemeinsam gibt es nur, wenn die Ausschreibung eine offene Klasse vorsieht
     */
    public static Pruefung pruefe(Regelwerksdefinition regeln, Runde runde, Klassenkennung k, Klassenkennung ziel,
                                  boolean nachSpo, boolean meisterschaft) {
        if (k.equals(ziel)) return new Pruefung(null, null);
        String name = regeln.klasse(runde, k).name();
        String in = regeln.klasse(runde, ziel).name();
        if (!k.bogenklasse().equals(ziel.bogenklasse())) {
            return new Pruefung(name + " und " + in + " schießen mit verschiedenen Bögen und können keine gemeinsame Mannschaft bilden.", null);
        }
        String hinweis = null;
        if (nachSpo) {
            boolean gleicheAltersklasse = k.altersgruppe().equals(ziel.altersgruppe());
            if (!gleicheAltersklasse && !Hoehermeldung.istHoeher(Altersklasse.valueOf(k.altersgruppe()), Altersklasse.valueOf(ziel.altersgruppe()))) {
                return new Pruefung(name + " darf nach SpO 0.7.1.1 nicht in der Mannschaft " + in + " schießen.", null);
            }
            if (k.geschlecht() != ziel.geschlecht()) {
                hinweis = name + " und " + in + " gemeinsam geht nach SpO 0.7.2.2 nur als offene Klasse. Das muss in der Ausschreibung stehen.";
            }
        }
        String anders = unterschied(regeln, runde, k, ziel, meisterschaft);
        if (anders != null) hinweis = hinweis == null ? anders : hinweis + " " + anders;
        return new Pruefung(null, hinweis);
    }

    /** Verschiedene Entfernung oder Auflage macht den Vergleich ungerecht. Nur ein Hinweis. */
    private static String unterschied(Regelwerksdefinition regeln, Runde runde, Klassenkennung a, Klassenkennung b, boolean meisterschaft) {
        Optional<Wettkampfvorgabe> x = regeln.vorgabe(runde, a, meisterschaft);
        Optional<Wettkampfvorgabe> y = regeln.vorgabe(runde, b, meisterschaft);
        String was = null;
        if (x.isPresent() && y.isPresent()) {
            if (x.get().entfernungMeter() != y.get().entfernungMeter()) {
                was = "auf " + x.get().entfernungMeter() + " m, " + regeln.klasse(runde, b).name() + " auf " + y.get().entfernungMeter() + " m";
            } else if (java.util.Collections.disjoint(regeln.auflagen(runde, a, meisterschaft), regeln.auflagen(runde, b, meisterschaft))) {
                was = "auf " + x.get().auflage().kurz() + ", " + regeln.klasse(runde, b).name() + " auf " + y.get().auflage().kurz();
            }
        } else {
            var p = regeln.pflock(runde, a);
            var q = regeln.pflock(runde, b);
            if (p.isPresent() && q.isPresent() && p.get() != q.get()) {
                was = "vom Pflock " + p.get().bezeichnung() + ", " + regeln.klasse(runde, b).name() + " von " + q.get().bezeichnung();
            }
        }
        return was == null ? null : regeln.klasse(runde, a).name() + " schießt " + was + ". Die Ergebnisse sind schwer vergleichbar.";
    }
}
