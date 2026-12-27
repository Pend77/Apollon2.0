package de.apollon.server.api;

import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import java.net.URI;

/**
 * Fehlerantworten nennen weiter {@code type} und {@code instance} (Pfad der Anfrage). Spring füllt beide seit Version 7
 * nicht mehr von selbst.
 */
@RestControllerAdvice
class Fehlerantwort implements ResponseBodyAdvice<ProblemDetail> {

    private static final URI OHNE_TYP = URI.create("about:blank");

    @Override
    public boolean supports(MethodParameter methode, Class<? extends HttpMessageConverter<?>> konverter) {
        return ProblemDetail.class.isAssignableFrom(methode.getParameterType());
    }

    @Override
    public ProblemDetail beforeBodyWrite(ProblemDetail p, MethodParameter methode, MediaType art,
                                         Class<? extends HttpMessageConverter<?>> konverter,
                                         ServerHttpRequest anfrage, ServerHttpResponse antwort) {
        if (p != null) {
            if (p.getType() == null) p.setType(OHNE_TYP);
            if (p.getInstance() == null) p.setInstance(URI.create(anfrage.getURI().getRawPath()));
        }
        return p;
    }
}
