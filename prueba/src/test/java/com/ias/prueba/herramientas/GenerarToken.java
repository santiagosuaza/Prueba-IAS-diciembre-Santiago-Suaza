package com.ias.prueba.herramientas;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Herramienta local (ADR-006), no va en producción: emite un JWT HS256 con sub, agencia y rol, firmado con
 * JWT_SECRET y válido 8 horas. Uso: {@code .\gradlew.bat -q generarToken --args="l.rendon AG-12 ANALISTA"}.
 */
public final class GenerarToken {

    private static final Duration VIGENCIA = Duration.ofHours(8);
    /** Mismo valor por defecto que application.yml; solo para desarrollo local. */
    private static final String SECRETO_LOCAL = "un-secreto-local-de-al-menos-32-bytes-0123";

    private GenerarToken() {
    }

    public static void main(String[] args) {
        String secreto = System.getenv().getOrDefault("JWT_SECRET", SECRETO_LOCAL);
        if (args.length != 3 || secreto == null || secreto.isBlank()) {
            System.err.println("Uso: JWT_SECRET=<secreto> generarToken --args=\"<usuario> <agencia> <rol>\"");
            System.exit(1);
        }
        System.out.println(generar(secreto, args[0], args[1], args[2]));
    }

    static String generar(String secreto, String usuario, String agencia, String rol) {
        var clave = new SecretKeySpec(secreto.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        var codificador = new NimbusJwtEncoder(new ImmutableSecret<>(clave));
        Instant ahora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(usuario)
                .claim("agencia", agencia)
                .claim("rol", rol)
                .issuedAt(ahora)
                .expiresAt(ahora.plus(VIGENCIA))
                .build();
        JwsHeader cabecera = JwsHeader.with(MacAlgorithm.HS256).build();
        return codificador.encode(JwtEncoderParameters.from(cabecera, claims)).getTokenValue();
    }
}
