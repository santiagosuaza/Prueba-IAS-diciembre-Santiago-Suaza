package com.ias.prueba.infrastructure.security;

import com.ias.prueba.domain.model.analista.Analista;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import reactor.test.StepVerifier;

/** RN-11: el analista sale del token (sub y agencia), nunca del cuerpo ni de la URL. */
class AnalistaAutenticadoTest {

    private final AnalistaAutenticado analistaAutenticado = new AnalistaAutenticado();

    @Test
    void dadoJwtDePVargasEnAg07_cuandoSeObtiene_entoncesAnalistaPVargasAg07() {
        // Dado
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "HS256")
                .subject("p.vargas").claim("agencia", "AG-07").claim("rol", "ANALISTA").build();

        // Cuando / Entonces
        StepVerifier.create(analistaAutenticado.obtener()
                        .contextWrite(ReactiveSecurityContextHolder.withAuthentication(new JwtAuthenticationToken(jwt))))
                .expectNext(new Analista("p.vargas", "AG-07"))
                .verifyComplete();
    }

    @Test
    void dadoSinContextoDeSeguridad_cuandoSeObtiene_entoncesSinCredenciales() {
        // Dado: ningún contexto de seguridad

        // Cuando / Entonces
        StepVerifier.create(analistaAutenticado.obtener())
                .expectErrorMatches(e -> e instanceof AuthenticationCredentialsNotFoundException
                        && e.getMessage().equals("Sin token JWT"))
                .verify();
    }
}
