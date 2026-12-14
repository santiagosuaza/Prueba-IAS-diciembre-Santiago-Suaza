package com.ias.prueba.infrastructure.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import reactor.core.publisher.Mono;

/**
 * Cadena de seguridad reactiva y stateless (RF-05, RN-15). Sin token o token inválido → 401; rol distinto de
 * ANALISTA → 403. POST /auth/login es público (ADR-018). CSRF desactivado porque no hay cookies de sesión: el token
 * viaja en el header Authorization.
 */
@Configuration
@EnableWebFluxSecurity
public class SeguridadConfig {

    private static final String[] RUTAS_PUBLICAS = {
        "/actuator/health", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**", "/webjars/**"
    };

    @Bean
    public SecurityWebFilterChain cadenaSeguridad(ServerHttpSecurity http,
                                                  Converter<Jwt, Mono<AbstractAuthenticationToken>> conversorJwt) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .logout(ServerHttpSecurity.LogoutSpec::disable)
                .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
                .authorizeExchange(rutas -> rutas
                        .pathMatchers(RUTAS_PUBLICAS).permitAll()
                        .pathMatchers(HttpMethod.POST, "/auth/login").permitAll()
                        .pathMatchers("/solicitudes/**").hasRole("ANALISTA")
                        .anyExchange().authenticated())
                .oauth2ResourceServer(recurso -> recurso.jwt(jwt -> jwt.jwtAuthenticationConverter(conversorJwt)))
                .build();
    }
}
