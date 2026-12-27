package de.apollon.server.ki;

/**
 * Wer die Dokumente liest (11 Aufgabe L5). Kein Wechsel ohne Zutun des Anwenders: Die Zustimmung gilt nur für den
 * genannten Anbieter (L5 Punkt 6).
 *
 * @param name          für die Oberfläche und die Zustimmungsfrage
 * @param adresse       Grundadresse der Schnittstelle, null bei „Andere“ (dort trägt der Anwender sie ein)
 * @param schluesselSeite wo es den Schlüssel gibt, null bei „Andere“
 */
public enum Anbieter {

    ANTHROPIC("Claude (Anthropic)", "Anthropic", "https://api.anthropic.com", "https://platform.claude.com/settings/keys"),
    OPENAI("ChatGPT (OpenAI)", "OpenAI", "https://api.openai.com", "https://platform.openai.com/api-keys"),
    GEMINI("Gemini (Google)", "Google", "https://generativelanguage.googleapis.com", "https://aistudio.google.com/apikey"),
    ANDERE("Andere (OpenAI-kompatibel)", null, null, null);

    private final String name;
    private final String firma;
    private final String adresse;
    private final String schluesselSeite;

    Anbieter(String name, String firma, String adresse, String schluesselSeite) {
        this.name = name;
        this.firma = firma;
        this.adresse = adresse;
        this.schluesselSeite = schluesselSeite;
    }

    public String anzeigename() {
        return name;
    }

    /** Wer das Dokument bekommt, für die Zustimmungsfrage. Bei „Andere“ null, dort nennt Apollon die Adresse. */
    public String firma() {
        return firma;
    }

    public String adresse() {
        return adresse;
    }

    public String schluesselSeite() {
        return schluesselSeite;
    }

    /** Bei „Andere“ geht es auch ohne Schlüssel, zum Beispiel mit einem Modell auf diesem Rechner. */
    public boolean schluesselNoetig() {
        return this != ANDERE;
    }
}
