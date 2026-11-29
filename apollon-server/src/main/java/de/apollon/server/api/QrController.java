package de.apollon.server.api;

import de.apollon.domain.util.QrCode;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.TimeUnit;

/** QR-Code als SVG, z. B. für die Adresse der Eingabe einer Scheibe. Erzeugt im Programm, ohne Internet. */
@RestController
class QrController {

    @GetMapping(value = "/api/qr.svg")
    ResponseEntity<String> qr(@RequestParam String text) {
        if (text.length() > 200) throw new IllegalArgumentException("Der Text ist für einen QR-Code zu lang.");
        return ResponseEntity.ok()
                .contentType(MediaType.valueOf("image/svg+xml"))
                .cacheControl(CacheControl.maxAge(1, TimeUnit.DAYS))
                .body(QrCode.erzeuge(text).svg(4));
    }
}
