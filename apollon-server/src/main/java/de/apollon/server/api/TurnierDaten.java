package de.apollon.server.api;

import de.apollon.domain.model.Ebene;
import de.apollon.domain.model.Turniertyp;
import de.apollon.domain.regelwerk.Regelwerk;
import de.apollon.server.turnier.Turnier;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Ein Turnier, wie es die Oberfläche sieht. Muss innerhalb einer Transaktion erzeugt werden. */
record TurnierDaten(Long id, String name, Turniertyp typ, String typBezeichnung, LocalDate datum, String ort,
                    String veranstalter, String gesamttitel, int durchgaenge, int distanzen,
                    boolean meisterschaft, boolean finale, boolean rekorde, boolean mannschaften,
                    String mannschaftsregel, boolean vereinsmannschaften, int wizardSchritt,
                    List<DurchgangDaten> durchgangsplan, List<KlasseDaten> klassen,
                    String einladung, String bankverbindung, String startkarte, boolean abgeschlossen,
                    int sportjahr, boolean folgendesSportjahr, Ebene ebene,
                    Regelwerk regelwerk, String regelwerkBezeichnung, String runde, boolean international,
                    Integer scheiben, Integer schuetzenJeScheibe, boolean plaetzeJeKlasse, Integer mindestzahlKlasse,
                    Integer plaetzeGesamt, String scheibenwort, boolean nurMannschaften, Long logo) {

    record DurchgangDaten(int nummer, String titel, String titelZettel, LocalDate datum, LocalDateTime startzeit) {
    }

    record KlasseDaten(int nummer, String name, String spoZiffer, Integer durchgang, int finalgroesse, BigDecimal startgeld,
                       Integer qualiRinge, Integer qualiAnzahl, String bogenklasse, String altersgruppe,
                       de.apollon.domain.model.Geschlecht geschlecht, Integer plaetze) {
    }

    static TurnierDaten von(Turnier t) {
        return new TurnierDaten(t.getId(), t.getName(), t.getTyp(), t.runde().name(), t.getDatum(), t.getOrt(),
                t.getVeranstalter(), t.getGesamttitel(), t.getDurchgaenge(), t.getDistanzen(),
                t.isMeisterschaft(), t.isFinale(), t.isRekorde(), t.isMannschaften(),
                t.getMannschaftsregel(), t.isVereinsmannschaften(), t.getWizardSchritt(),
                t.getDurchgangsplan().stream().map(d -> new DurchgangDaten(d.getNummer(), d.getTitel(),
                        d.getTitelZettel(), d.getDatum(), d.getStartzeit())).toList(),
                t.getKlassen().stream().map(k -> new KlasseDaten(k.getNummer(), k.getName(), k.getSpoZiffer(), k.getDurchgang(),
                        k.getFinalEinzel(), k.getStartgeld(), k.getQualiRinge(), k.getQualiAnzahl(),
                        k.getBogenklasse(), k.getAltersgruppe(), k.getGeschlecht(), k.getPlaetze())).toList(),
                t.getEinladungText(), t.getBankverbindung(), t.getStartkartenText(), t.isAbgeschlossen(),
                t.getSportjahr(), t.isFolgendesSportjahr(), t.getEbene(),
                t.getRegelwerk(), t.getRegelwerk().bezeichnung(), t.runde().schluessel(), t.isInternational(),
                t.getScheiben(), t.getSchuetzenJeScheibe(), t.isPlaetzeJeKlasse(), t.getMindestzahlKlasse(),
                t.plaetzeGesamt(), t.scheibenwort(), t.isNurMannschaften(), t.getLogoId());
    }
}
