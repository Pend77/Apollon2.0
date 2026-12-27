package de.apollon.server.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;

/**
 * Fehler werden als verständlicher deutscher Text an die Oberfläche gegeben.
 * Interne Java-Meldungen gelangen nie zum Benutzer.
 */
@RestControllerAdvice
class Fehlerbehandlung {

    /** Fachliche Fehler aus dem Fachkern oder den Entities, deren Text bereits für Benutzer gedacht ist. */
    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail ungueltig(IllegalArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    /** Die Oberfläche bietet daraufhin "Trotzdem anlegen" an. */
    @ExceptionHandler(de.apollon.server.teilnehmer.TeilnehmerService.MoeglicheDublette.class)
    ProblemDetail dublette(RuntimeException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
        p.setProperty("dublette", true);
        return p;
    }

    /** Die Oberfläche fragt daraufhin, ob die Vorlage ersetzt werden soll (07 G1). */
    @ExceptionHandler(de.apollon.server.vorlage.VorlageService.NameVergeben.class)
    ProblemDetail vorlageVorhanden(RuntimeException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
        p.setProperty("ersetzen", true);
        return p;
    }

    /**
     * Zwei Geräte haben gleichzeitig dasselbe geändert (Optimistic Locking) oder gleichzeitig dasselbe
     * Ergebnis neu angelegt (Eindeutigkeit in der Datenbank).
     */
    @ExceptionHandler({org.springframework.orm.ObjectOptimisticLockingFailureException.class,
            org.springframework.dao.DataIntegrityViolationException.class})
    ProblemDetail gleichzeitig(RuntimeException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "Ein anderes Gerät hat das gerade geändert. Bitte die Seite neu laden und noch einmal eingeben.");
    }

    /**
     * Eine Änderung braucht eine Begründung (07 A2). Die Oberfläche erkennt das an {@code begruendung}, fragt
     * "Warum wird das geändert?" und schickt die Anfrage mit der Antwort noch einmal.
     */
    @ExceptionHandler(de.apollon.domain.protokoll.Begruendungspflicht.Fehlt.class)
    ProblemDetail begruendung(de.apollon.domain.protokoll.Begruendungspflicht.Fehlt e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.PRECONDITION_REQUIRED, e.getMessage());
        p.setProperty("begruendung", e.stufe().name());
        p.setProperty("frage", de.apollon.domain.protokoll.Begruendungspflicht.FRAGE);
        return p;
    }

    /** Die KI konnte nicht helfen (07 I1 Punkt 4). Die Meldung sagt, dass es von Hand weitergeht. */
    @ExceptionHandler(de.apollon.server.ki.KiFehler.class)
    ProblemDetail ki(de.apollon.server.ki.KiFehler e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
        p.setProperty("ki", true);
        return p;
    }

    /** Das Hochladen ins Internet ging nicht (14 M16). */
    @ExceptionHandler(de.apollon.server.upload.UploadFehler.class)
    ProblemDetail upload(de.apollon.server.upload.UploadFehler e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
    }

    @ExceptionHandler(NichtGefunden.class)
    ProblemDetail nichtGefunden(NichtGefunden e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    /** Pflichtfelder fehlen. Die Texte stehen an den Annotationen der Anfrage. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail pflichtfelder(MethodArgumentNotValidException e) {
        List<String> meldungen = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getDefaultMessage()).distinct().sorted().toList();
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, String.join(" ", meldungen));
        p.setProperty("meldungen", meldungen);
        return p;
    }

    /** Ein Wert in der Adresse passt nicht, z. B. eine unbekannte Turnierart. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ProblemDetail falscherWert(MethodArgumentTypeMismatchException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Den Wert \"" + e.getValue() + "\" kennt Apollon hier nicht.");
    }

    /**
     * Der Browser hat die Verbindung geschlossen, z. B. weil jemand den Monitor zumacht (14 M22 Fund P14).
     * Es ist niemand mehr da, der eine Antwort liest, und es ist kein Fehler.
     */
    @ExceptionHandler(org.springframework.web.context.request.async.AsyncRequestNotUsableException.class)
    void getrennt() {
    }

    /** Hochgeladene Datei über der Grenze aus {@code spring.servlet.multipart}. */
    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    ProblemDetail zuGross(org.springframework.web.multipart.MaxUploadSizeExceededException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.PAYLOAD_TOO_LARGE,
                "Die Datei ist zu groß. Bitte eine kleinere Datei wählen.");
    }

    /** Die Anfrage ist kein lesbares JSON oder enthält einen unbekannten Wert. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ProblemDetail unlesbar(HttpMessageNotReadableException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Die Eingaben konnten nicht gelesen werden. Bitte die Werte prüfen.");
    }
}
