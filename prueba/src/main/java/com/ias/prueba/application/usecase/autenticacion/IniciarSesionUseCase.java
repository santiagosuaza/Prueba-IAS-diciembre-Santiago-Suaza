package com.ias.prueba.application.usecase.autenticacion;

import com.ias.prueba.domain.exception.CredencialesInvalidasException;
import com.ias.prueba.domain.model.analista.TokenAcceso;
import com.ias.prueba.domain.model.analista.gateways.CredencialesPort;
import com.ias.prueba.domain.model.analista.gateways.EmisorTokenPort;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * Inicio de sesión (ADR-018): verifica las credenciales y emite el token de acceso. Usuario inexistente y clave
 * incorrecta producen la misma CredencialesInvalidasException. Sin @Transactional: no toca la base de datos.
 */
@Service
public class IniciarSesionUseCase {

    private final CredencialesPort credenciales;
    private final EmisorTokenPort emisorToken;

    public IniciarSesionUseCase(CredencialesPort credenciales, EmisorTokenPort emisorToken) {
        this.credenciales = credenciales;
        this.emisorToken = emisorToken;
    }

    public Mono<TokenAcceso> ejecutar(String usuario, String clave) {
        return credenciales.autenticar(usuario, clave)
                .switchIfEmpty(Mono.error(() -> new CredencialesInvalidasException(usuario)))
                .map(emisorToken::emitir);
    }
}
