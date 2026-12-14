package com.ias.prueba.infrastructure.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ias.prueba.domain.model.analista.Analista;
import com.ias.prueba.domain.model.analista.AnalistaAcreditado;
import com.ias.prueba.domain.model.analista.TokenAcceso;
import com.ias.prueba.infrastructure.config.SeguridadProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import reactor.test.StepVerifier;

/**
 * ADR-018: el token del login se firma con la misma clave y claims que valida JwtConfig (ADR-006). Se decodifica con
 * el decoder real; el reloj fijo usa la hora actual (truncada a segundos) porque el decoder valida exp contra el reloj
 * del sistema.
 */
class JwtEmisorAdapterTest {

    private static final String SECRETO = "secreto-de-pruebas-de-al-menos-32-bytes!!";
    private static final String OTRO_SECRETO = "otro-secreto-distinto-de-al-menos-32-bytes";
    private static final Instant AHORA = Instant.now().truncatedTo(ChronoUnit.SECONDS);
    private static final Clock RELOJ = Clock.fixed(AHORA, ZoneId.of("America/Bogota"));
    private static final AnalistaAcreditado RENDON =
            new AnalistaAcreditado(new Analista("l.rendon", "AG-12"), "ANALISTA");

    private final ReactiveJwtDecoder decoder = new JwtConfig().jwtDecoder(SECRETO);

    @Test
    void dadoAnalistaAcreditado_cuandoEmite_entoncesTokenConSubAgenciaRolYVigenciaDe8Horas() {
        // Dado
        var emisor = emisor(SECRETO, 8);

        // Cuando
        TokenAcceso token = emisor.emitir(RENDON);

        // Entonces
        assertEquals(28_800, token.expiraEnSegundos());
        StepVerifier.create(decoder.decode(token.valor()))
                .assertNext(jwt -> {
                    assertEquals("HS256", jwt.getHeaders().get("alg").toString());
                    assertEquals("l.rendon", jwt.getSubject());
                    assertEquals("AG-12", jwt.getClaimAsString("agencia"));
                    assertEquals("ANALISTA", jwt.getClaimAsString("rol"));
                    assertEquals(AHORA, jwt.getIssuedAt());
                    assertEquals(Duration.ofHours(8), Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt()));
                })
                .verifyComplete();
    }

    @Test
    void dadoTokenEmitido_cuandoSeConvierteConLaCadenaDeSeguridad_entoncesAutoridadRoleAnalista() {
        // Dado
        var token = emisor(SECRETO, 8).emitir(RENDON);

        // Cuando / Entonces: el token del login sirve para GET /solicitudes (hasRole ANALISTA)
        StepVerifier.create(decoder.decode(token.valor()).flatMap(jwt -> new JwtConfig().conversorJwt().convert(jwt)))
                .assertNext(autenticacion -> assertEquals(List.of("ROLE_ANALISTA"), autenticacion.getAuthorities()
                        .stream().map(a -> a.getAuthority()).filter(a -> a.startsWith("ROLE_")).toList()))
                .verifyComplete();
    }

    @Test
    void dadoVigenciaConfiguradaDe1Hora_cuandoEmite_entoncesExpiraEn3600Segundos() {
        // Dado
        var emisor = emisor(SECRETO, 1);

        // Cuando
        TokenAcceso token = emisor.emitir(RENDON);

        // Entonces
        assertEquals(3_600, token.expiraEnSegundos());
        StepVerifier.create(decoder.decode(token.valor()))
                .assertNext(jwt -> assertEquals(AHORA.plus(Duration.ofHours(1)), jwt.getExpiresAt()))
                .verifyComplete();
    }

    @Test
    void dadoTokenFirmadoConOtroSecreto_cuandoSeDecodifica_entoncesFirmaInvalida() {
        // Dado
        var token = emisor(OTRO_SECRETO, 8).emitir(RENDON);

        // Cuando / Entonces
        StepVerifier.create(decoder.decode(token.valor()))
                .expectErrorMatches(e -> e instanceof BadJwtException
                        && e.getMessage().equals("Failed to validate the token"))
                .verify();
    }

    @Test
    void dadoSecretoDeMenosDe32Bytes_cuandoSeCreaElEmisor_entoncesIllegalState() {
        // Dado
        String corto = "x".repeat(31);

        // Cuando
        var ex = assertThrows(IllegalStateException.class, () -> emisor(corto, 8));

        // Entonces
        assertEquals("JWT_SECRET debe tener al menos 32 bytes", ex.getMessage());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void dadoVigenciaNoPositiva_cuandoSeCreaElEmisor_entoncesIllegalState(int vigenciaHoras) {
        // Dado / Cuando
        var ex = assertThrows(IllegalStateException.class, () -> emisor(SECRETO, vigenciaHoras));

        // Entonces: falla al arrancar, no con 500 en cada login (Me-L1)
        assertEquals("seguridad.jwt.vigencia-horas debe ser positiva", ex.getMessage());
    }

    private static JwtEmisorAdapter emisor(String secreto, int vigenciaHoras) {
        var propiedades = new SeguridadProperties(new SeguridadProperties.Jwt(secreto, vigenciaHoras), List.of());
        return new JwtEmisorAdapter(propiedades, RELOJ);
    }
}
