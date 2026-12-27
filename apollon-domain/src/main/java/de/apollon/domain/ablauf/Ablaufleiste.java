package de.apollon.domain.ablauf;

import de.apollon.domain.model.Turniertyp;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Startseite eines Turniers: acht Stationen mit Ampel und genau einem vorgeschlagenen nächsten Schritt
 * (docs/02_Wizards.md, Leitidee).
 * Ampel: grau = noch nicht dran, gelb = begonnen oder Warnung, grün = erledigt.
 * Stationen, die das Turnier nicht braucht, werden ausgeblendet.
 */
public record Ablaufleiste(List<Eintrag> stationen, Optional<Station> naechste) {

    public enum Fortschritt { OFFEN, BEGONNEN, WARNUNG, ERLEDIGT }

    public enum Ampel { GRAU, GELB, GRUEN }

    public record Eintrag(Station station, Ampel ampel) {
    }

    /**
     * @param typ         Turnierart, Finale gibt es nur in der Halle und im Freien (SpO 6.4.3.2, 6.5.3.2)
     * @param finale      ob im Turnier ein Finale geschossen wird
     * @param fortschritt Stand je Station, fehlende Stationen gelten als offen
     */
    public static Ablaufleiste berechne(Turniertyp typ, boolean finale, Map<Station, Fortschritt> fortschritt) {
        return berechne(typ.finaleMoeglich(), finale, fortschritt);
    }

    /**
     * @param finaleMoeglich ob die Runde des Regelwerks ein Finale kennt
     */
    public static Ablaufleiste berechne(boolean finaleMoeglich, boolean finale, Map<Station, Fortschritt> fortschritt) {
        List<Eintrag> sichtbar = new ArrayList<>();
        Station naechste = null;
        for (Station s : Station.values()) {
            if (s == Station.FINALE && !(finale && finaleMoeglich)) continue;
            Fortschritt f = fortschritt.getOrDefault(s, Fortschritt.OFFEN);
            sichtbar.add(new Eintrag(s, switch (f) {
                case OFFEN -> Ampel.GRAU;
                case BEGONNEN, WARNUNG -> Ampel.GELB;
                case ERLEDIGT -> Ampel.GRUEN;
            }));
            if (naechste == null && f != Fortschritt.ERLEDIGT) naechste = s;
        }
        // Ein abgeschlossenes Turnier ist fertig, auch wenn nie ein Schießzettel gedruckt wurde (altes Apollon, 14 M15)
        if (fortschritt.get(Station.ABSCHLUSS) == Fortschritt.ERLEDIGT) naechste = null;
        return new Ablaufleiste(List.copyOf(sichtbar), Optional.ofNullable(naechste));
    }
}
