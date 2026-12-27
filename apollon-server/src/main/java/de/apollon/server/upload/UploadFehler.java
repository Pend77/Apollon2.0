package de.apollon.server.upload;

/** Das Hochladen ging nicht. Der Text ist für das Büro gedacht und enthält nie das Passwort. */
public class UploadFehler extends RuntimeException {
    UploadFehler(String text, Throwable grund) {
        super(text, grund);
    }

    UploadFehler(String text) {
        super(text);
    }
}
