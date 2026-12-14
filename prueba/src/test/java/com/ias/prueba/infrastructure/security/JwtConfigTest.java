package com.ias.prueba.infrastructure.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import reactor.test.StepVerifier;

/** ADR-006: HS256 local, claim agencia obligatoria, rol → ROLE_<rol>, secreto de al menos 32 bytes. */
class JwtConfigTest {

    private static final String SECRETO = "secreto-de-pruebas-de-al-menos-32-bytes!!";
    private static final String OTRO_SECRETO = "otro-secreto-distinto-de-al-menos-32-bytes";

    private final JwtConfig config = new JwtConfig();
    private final ReactiveJwtDecoder decoder = config.jwtDecoder(SECRETO);

    @Test
    void dadoSecretoDeMenosDe32Bytes_cuandoSeCreaLaClave_entoncesIllegalState() {
        // Dado
        String corto = "corto-31-bytes-xxxxxxxxxxxxxxxx";

        // Cuando
        var ex = assertThrows(IllegalStateException.class, () -> JwtConfig.clave(corto));

        // Entonces
        assertEquals("JWT_SECRET debe tener al menos 32 bytes", ex.getMessage());
    }

    @Test
    void dadoSecretoDe32Bytes_cuandoSeCreaLaClave_entoncesHmacSha256() {
        // Dado
        String justo = "x".repeat(32);

        // Cuando
        var clave = JwtConfig.clave(justo);

        // Entonces
        assertEquals("HmacSHA256", clave.getAlgorithm());
        assertEquals(32, clave.getEncoded().length);
    }

    @Test
    void dadoJwtValidoConAgencia_cuandoSeDecodifica_entoncesEntregaSubYAgencia() {
        // Dado
        String token = token(SECRETO, "AG-12", Instant.now().plus(Duration.ofHours(1)));

        // Cuando / Entonces
        StepVerifier.create(decoder.decode(token))
                .assertNext(jwt -> {
                    assertEquals("l.rendon", jwt.getSubject());
                    assertEquals("AG-12", jwt.getClaimAsString("agencia"));
                })
                .verifyComplete();
    }

    @Test
    void dadoJwtSinAgencia_cuandoSeDecodifica_entoncesFalla() {
        // Dado
        String token = token(SECRETO, null, Instant.now().plus(Duration.ofHours(1)));

        // Cuando / Entonces
        StepVerifier.create(decoder.decode(token))
                .expectErrorMatches(e -> e instanceof BadJwtException && e.getMessage().contains("agencia"))
                .verify();
    }

    @Test
    void dadoJwtFirmadoConOtroSecreto_cuandoSeDecodifica_entoncesFalla() {
        // Dado
        String token = token(OTRO_SECRETO, "AG-12", Instant.now().plus(Duration.ofHours(1)));

        // Cuando / Entonces
        StepVerifier.create(decoder.decode(token))
                .expectErrorMatches(e -> e instanceof BadJwtException && e.getMessage().equals("Failed to validate the token"))
                .verify();
    }

    @Test
    void dadoJwtExpirado_cuandoSeDecodifica_entoncesFalla() {
        // Dado
        String token = token(SECRETO, "AG-12", Instant.now().minus(Duration.ofHours(1)));

        // Cuando / Entonces
        StepVerifier.create(decoder.decode(token))
                .expectErrorMatches(e -> e instanceof BadJwtException && e.getMessage().contains("expired"))
                .verify();
    }

    @Test
    void dadoJwtConRolAnalista_cuandoSeConvierte_entoncesAutoridadRoleAnalista() {
        // Dado
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "HS256")
                .subject("l.rendon").claim("rol", "ANALISTA").claim("agencia", "AG-12").build();

        // Cuando / Entonces
        StepVerifier.create(config.conversorJwt().convert(jwt))
                .assertNext(autenticacion -> {
                    assertEquals("l.rendon", autenticacion.getName());
                    // Spring Security 7 añade además FACTOR_BEARER (factor de autenticación usado)
                    List<String> autoridades =
                            autenticacion.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
                    assertEquals(List.of("ROLE_ANALISTA"),
                            autoridades.stream().filter(a -> a.startsWith("ROLE_")).toList());
                })
                .verifyComplete();
    }

    private static String token(String secreto, String agencia, Instant expira) {
        var clave = new SecretKeySpec(secreto.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        var claims = JwtClaimsSet.builder().subject("l.rendon").claim("rol", "ANALISTA")
                .issuedAt(expira.minus(Duration.ofHours(2))).expiresAt(expira);
        if (agencia != null) {
            claims.claim("agencia", agencia);
        }
        var parametros = JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims.build());
        return new NimbusJwtEncoder(new ImmutableSecret<>(clave)).encode(parametros).getTokenValue();
    }
}
