package de.apollon.server.ki;

/**
 * Kann die KI gerade helfen? Die Oberfläche graut die KI-Knöpfe sonst aus (07 Aufgabe I1 Punkt 3).
 *
 * @param eingerichtet ein Schlüssel ist gespeichert
 * @param erreichbar   die KI hat eben geantwortet und den Schlüssel angenommen
 * @param hinweis      warum es nicht geht, als Satz für die Oberfläche, sonst null
 * @param anbieter     der gewählte Anbieter, die Oberfläche schickt ihn mit der Zustimmung zurück (11 L5 Punkt 5)
 * @param empfaenger   wer das Dokument bekommt, für die Zustimmungsfrage, z. B. „Anthropic“ oder „api.mistral.ai“
 * @param lokal        das Modell läuft auf diesem Rechner, kein Dokument verlässt den Laptop (L5 Punkt 7)
 */
public record KiStatus(boolean eingerichtet, boolean erreichbar, String modell, String hinweis, Anbieter anbieter,
                       String empfaenger, boolean lokal) {

    /** Ohne Angabe zum Anbieter, für Tests mit einer nachgebauten KI. */
    public KiStatus(boolean eingerichtet, boolean erreichbar, String modell, String hinweis) {
        this(eingerichtet, erreichbar, modell, hinweis, Anbieter.ANTHROPIC, Anbieter.ANTHROPIC.firma(), false);
    }

    static KiStatus fuer(Zugang z, boolean erreichbar, String hinweis) {
        return new KiStatus(z.eingerichtet(), erreichbar, z.modell(), hinweis, z.anbieter(), z.empfaenger(), z.lokal());
    }
}
