package de.apollon.domain.finale;

/** Warum in einem Match nicht geschossen wird. Ohne Angabe wird geschossen. */
public enum Matchausgang {
    /** Es kann keinen Gegner geben ({@link Freilose}). */
    FREILOS,
    /** Auf keine Seite kann jemand kommen ({@link Freilose}). */
    ENTFALLEN,
    /**
     * Ein Gegner ist nicht angetreten, der Anwesende gewinnt ohne Zettel (World Archery Book 3, 11.4.2). Die SpO regelt
     * das nur für das Stechen (6.4.3.2.5.1, 6.4.3.2.6.1, 6.5.3.2.5.1, 6.5.3.2.6.1: wer nicht antritt, verliert). Für das
     * Match gilt bei allen Verbänden dasselbe (Vorgabe des Anwenders, 04_Offene_Fragen Nr. 88).
     */
    NICHT_ANGETRETEN
}
