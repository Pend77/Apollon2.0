package de.apollon.server.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Leitet Angular-Routen (z. B. /eingabe, /turnier/3) auf index.html, damit Neuladen funktioniert. */
@Controller
class SpaWeiterleitung {

    @GetMapping({"/hilfe", "/hilfe/**", "/ueber", "/eingabe", "/eingabe/**", "/turnier/**", "/monitor/**", "/finale/**", "/druck/**", "/liga", "/liga/**", "/rekorde", "/schuetzen", "/vereine", "/logos", "/urkunden", "/vorlagen", "/einstellungen", "/stil", "/anleitung/ki", "/sicherung", "/altes-apollon", "/nur-laptop"})
    String index() {
        return "forward:/index.html";
    }
}
