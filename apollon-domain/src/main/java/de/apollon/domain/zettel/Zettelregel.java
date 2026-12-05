package de.apollon.domain.zettel;

/**
 * Welche Summe gilt, wenn die Summe auf dem Papierzettel nicht zur Summe der Pfeilwerte auf demselben Zettel passt
 * (07_Neue_Anforderungen D1 Punkt 5). Die Pfeilwerte des Zettels gelten immer vor denen des Tablets.
 */
public enum Zettelregel {

    /**
     * Die niedrigere Summe gilt. WA Book 3, 12.4.1: Ist die Summe auf der Karte niedriger, gilt sie, ist sie höher,
     * gilt die richtige Summe. DBSV WKO 1.6.7: bei Unstimmigkeit das niedrigere Gesamtergebnis.
     * DSB SpO 6.6.7.5 und 6.7.8.5 für Feld und 3D. DFBV und IFAA regeln es nicht, dort gilt dieselbe Regel (08).
     */
    NIEDRIGERE_SUMME,

    /**
     * Die Summe der Pfeilwerte gilt, ein Additionsfehler wird berichtigt. DSB SpO 6.3.6.7.2 und 6.3.6.1.6
     * (das rechnerisch richtige Ergebnis) für Halle und Freiluft.
     */
    PFEILSUMME;

    /**
     * @param zettelsumme Summe, wie sie auf dem Zettel steht
     * @param pfeilsumme  Summe der Pfeilwerte des Zettels, null wenn die Pfeile nicht eingetippt wurden
     * @return die gültige Summe
     */
    public int summe(int zettelsumme, Integer pfeilsumme) {
        if (pfeilsumme == null) return zettelsumme;
        return this == PFEILSUMME ? pfeilsumme : Math.min(zettelsumme, pfeilsumme);
    }
}
