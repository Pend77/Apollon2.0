package de.apollon.server.api;

/** Ein angefragter Datensatz existiert nicht. Wird als 404 mit diesem Text gemeldet. */
class NichtGefunden extends RuntimeException {

    NichtGefunden(String meldung) {
        super(meldung);
    }
}
