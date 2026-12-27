package de.apollon.server.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Leitet Angular-Routen (z. B. /eingabe, /turnier/3) auf index.html, damit Neuladen funktioniert. */
@Controller
class SpaWeiterleitung {

    @GetMapping({"/eingabe", "/eingabe/**", "/turnier/**", "/monitor/**", "/finale/**", "/druck/**", "/liga", "/liga/**", "/rekorde", "/schuetzen", "/vereine", "/logos", "/urkunden", "/vorlagen", "/einstellungen", "/anleitung/ki", "/sicherung", "/altes-apollon", "/entwurf", "/nur-laptop"})
    String index() {
        return "forward:/index.html";
    }
}
