package de.apollon.domain.planung;

/** Scheibe (bzw. Gruppe bei Feld und 3D) und Position A bis D (3D bis F), Anzeige z. B. "12C". */
public record Startplatz(int scheibe, char position) {

    @Override
    public String toString() {
        return scheibe + String.valueOf(position);
    }
}
