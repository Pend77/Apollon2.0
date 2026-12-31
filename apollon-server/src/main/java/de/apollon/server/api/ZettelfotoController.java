package de.apollon.server.api;

import de.apollon.server.web.Zugriffsschutz;
import de.apollon.server.zettelfoto.ZettelfotoService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/** Fotos der Papierzettel (13 B9). Vom Tablet ist nur das Hochladen frei, siehe {@link Zugriffsschutz}. */
@RestController
@RequestMapping("/api/turnier/{turnierId}/zettelfoto")
class ZettelfotoController {

    private final ZettelfotoService service;

    ZettelfotoController(ZettelfotoService service) {
        this.service = service;
    }

    @PostMapping("/{startgruppe}/{scheibe}/{distanz}")
    Map<String, Integer> hochladen(@PathVariable long turnierId, @PathVariable int startgruppe, @PathVariable int scheibe,
                                   @PathVariable int distanz, @RequestPart("datei") MultipartFile datei, HttpServletRequest req)
            throws java.io.IOException {
        return Map.of("anzahl", service.hochladen(turnierId, startgruppe, scheibe, distanz, datei.getBytes(),
                Zugriffsschutz.laptop(req.getRemoteAddr()) ? "Laptop" : "Tablet"));
    }

    @GetMapping
    List<ZettelfotoService.Foto> liste(@PathVariable long turnierId) {
        return service.liste(turnierId);
    }

    @GetMapping("/{id}/bild")
    ResponseEntity<byte[]> bild(@PathVariable long turnierId, @PathVariable long id) {
        return service.bild(turnierId, id).map(b -> ResponseEntity.ok().cacheControl(CacheControl.noStore())
                        .header("X-Content-Type-Options", "nosniff").contentType(MediaType.IMAGE_JPEG).body(b))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void loeschen(@PathVariable long turnierId, @PathVariable long id) {
        service.loeschen(turnierId, id);
    }
}
