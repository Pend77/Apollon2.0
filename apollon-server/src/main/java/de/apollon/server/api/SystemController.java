package de.apollon.server.api;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.Inet4Address;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Adressen, unter denen Tablets im WLAN den Laptop erreichen (für den QR-Code auf der Turniertag-Seite). */
@RestController
@RequestMapping("/api/system")
class SystemController {

    @Value("${server.port:8080}")
    private int port;

    /** Ist dieses Gerät der Laptop der Turnierleitung? Die Oberfläche zeigt sonst nur Eingabe und Monitor. */
    record Zugriff(boolean laptop) {
    }

    @GetMapping("/zugriff")
    Zugriff zugriff(jakarta.servlet.http.HttpServletRequest req) {
        return new Zugriff(de.apollon.server.web.Zugriffsschutz.laptop(req.getRemoteAddr()));
    }

    @GetMapping("/adressen")
    List<String> adressen() throws SocketException {
        List<String> out = new ArrayList<>();
        for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) continue;
            ni.inetAddresses().filter(a -> a instanceof Inet4Address)
                    .forEach(a -> out.add("http://" + a.getHostAddress() + ":" + port));
        }
        return out;
    }
}
