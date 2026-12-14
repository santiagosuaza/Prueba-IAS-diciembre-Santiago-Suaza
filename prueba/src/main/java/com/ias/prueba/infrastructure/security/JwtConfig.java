package com.ias.prueba.infrastructure.security;

import java.nio.charset.StandardCharsets;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import reactor.core.publisher.Mono;

/**
 * JWT HS256 firmado y validado localmente (ADR-006). Valida firma, exp y que exista la claim agencia;
 * la claim rol se convierte en ROLE_&lt;rol&gt;. El secreto llega por la variable de entorno JWT_SECRET.
 */
@Configuration
public class JwtConfig {

    static final String CLAIM_ROL = "rol";
    private static final int MINIMO_BYTES_SECRETO = 32;

    @Bean
    public ReactiveJwtDecoder jwtDecoder(@Value("${seguridad.jwt.secreto}") String secreto) {
        NimbusReactiveJwtDecoder decoder = NimbusReactiveJwtDecoder.withSecretKey(clave(secreto))
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(validador());
        return decoder;
    }

    @Bean
    public Converter<Jwt, Mono<AbstractAuthenticationToken>> conversorJwt() {
        JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName(CLAIM_ROL);
        roles.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(roles);
        return new ReactiveJwtAuthenticationConverterAdapter(conversor);
    }

    /** Firma + exp/nbf (por defecto) + claim agencia no vacía: sin agencia no se puede aislar (RN-11). */
    static OAuth2TokenValidator<Jwt> validador() {
        OAuth2TokenValidator<Jwt> exigeAgencia = new JwtClaimValidator<String>(
                AnalistaAutenticado.CLAIM_AGENCIA, agencia -> agencia != null && !agencia.isBlank());
        return new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefault(), exigeAgencia);
    }

    static SecretKey clave(String secreto) {
        byte[] bytes = secreto.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MINIMO_BYTES_SECRETO) {
            throw new IllegalStateException("JWT_SECRET debe tener al menos 32 bytes");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }
}
