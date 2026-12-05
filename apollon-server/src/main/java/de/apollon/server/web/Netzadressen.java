package de.apollon.server.web;

import java.net.Inet4Address;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Adressen, unter denen Tablets und Handys im WLAN den Laptop erreichen. Für QR-Codes (W4, Finalzettel). */
public final class Netzadressen {

    private Netzadressen() {
    }

    /** Alle IPv4-Adressen der aktiven Netzwerkkarten, z. B. http://192.168.178.73:8080. */
    public static List<String> alle(int port) {
        List<String> out = new ArrayList<>();
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) continue;
                ni.inetAddresses().filter(a -> a instanceof Inet4Address)
                        .forEach(a -> out.add("http://" + a.getHostAddress() + ":" + port));
            }
        } catch (SocketException e) {
            // ohne Netz bleibt nur der Laptop selbst
        }
        return out;
    }

    /** Die gewählte Adresse oder die erste im WLAN, ohne Netz der Laptop selbst. Ohne Schrägstrich am Ende. */
    public static String basis(String gewaehlt, int port) {
        String a = gewaehlt != null && !gewaehlt.isBlank() ? gewaehlt
                : alle(port).stream().findFirst().orElse("http://localhost:" + port);
        return a.replaceAll("/+$", "");
    }
}
