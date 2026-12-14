package com.ias.prueba.infrastructure.security;

import com.ias.prueba.domain.model.analista.Analista;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Entrega el analista del token: sub = usuario y claim agencia (RN-11). Separado del controller para que las
 * pruebas con bindToController lo simulen sin montar la cadena de seguridad.
 */
@Component
public class AnalistaAutenticado {

    static final String CLAIM_AGENCIA = "agencia";

    public Mono<Analista> obtener() {
        return ReactiveSecurityContextHolder.getContext()
                .map(SecurityContext::getAuthentication)
                .filter(JwtAuthenticationToken.class::isInstance)
                .cast(JwtAuthenticationToken.class)
                .map(token -> new Analista(token.getName(), token.getToken().getClaimAsString(CLAIM_AGENCIA)))
                .switchIfEmpty(Mono.error(() -> new AuthenticationCredentialsNotFoundException("Sin token JWT")));
    }
}
