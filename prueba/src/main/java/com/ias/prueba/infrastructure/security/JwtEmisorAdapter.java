package com.ias.prueba.infrastructure.security;

import com.ias.prueba.domain.model.analista.AnalistaAcreditado;
import com.ias.prueba.domain.model.analista.TokenAcceso;
import com.ias.prueba.domain.model.analista.gateways.EmisorTokenPort;
import com.ias.prueba.infrastructure.config.SeguridadProperties;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

/**
 * Emite el JWT HS256 del inicio de sesión (ADR-018) con la misma clave y las mismas claims que valida JwtConfig
 * (ADR-006): sub = usuario, agencia, rol, iat y exp. El reloj inyectado permite fijar la hora en las pruebas.
 */
@Component
public class JwtEmisorAdapter implements EmisorTokenPort {

    private final JwtEncoder codificador;
    private final Clock reloj;
    private final Duration vigencia;

    public JwtEmisorAdapter(SeguridadProperties propiedades, Clock reloj) {
        this.codificador = new NimbusJwtEncoder(new ImmutableSecret<>(JwtConfig.clave(propiedades.jwt().secreto())));
        this.reloj = reloj;
        this.vigencia = vigencia(propiedades.jwt().vigenciaHoras());
    }

    /** Falla al arrancar (y no con 500 en cada login) si la vigencia configurada no es positiva. */
    private static Duration vigencia(int horas) {
        if (horas <= 0) {
            throw new IllegalStateException("seguridad.jwt.vigencia-horas debe ser positiva");
        }
        return Duration.ofHours(horas);
    }

    @Override
    public TokenAcceso emitir(AnalistaAcreditado acreditado) {
        Instant ahora = Instant.now(reloj);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(acreditado.analista().usuario())
                .claim(AnalistaAutenticado.CLAIM_AGENCIA, acreditado.analista().agencia())
                .claim(JwtConfig.CLAIM_ROL, acreditado.rol())
                .issuedAt(ahora)
                .expiresAt(ahora.plus(vigencia))
                .build();
        JwsHeader cabecera = JwsHeader.with(MacAlgorithm.HS256).build();
        String valor = codificador.encode(JwtEncoderParameters.from(cabecera, claims)).getTokenValue();
        return new TokenAcceso(valor, vigencia.toSeconds());
    }
}
