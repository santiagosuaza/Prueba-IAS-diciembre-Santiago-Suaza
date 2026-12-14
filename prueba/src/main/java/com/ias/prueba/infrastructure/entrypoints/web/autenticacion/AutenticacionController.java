package com.ias.prueba.infrastructure.entrypoints.web.autenticacion;

import com.ias.prueba.application.usecase.autenticacion.IniciarSesionUseCase;
import com.ias.prueba.infrastructure.entrypoints.web.autenticacion.dto.in.LoginRequest;
import com.ias.prueba.infrastructure.entrypoints.web.autenticacion.dto.out.LoginResponse;
import com.ias.prueba.infrastructure.entrypoints.web.autenticacion.mapper.AutenticacionRestMapper;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/** Inicio de sesión (ADR-018). Público. 200 con el token; 401 genérico si el usuario o la clave no coinciden. */
@RestController
@RequestMapping("/auth")
public class AutenticacionController {

    private final IniciarSesionUseCase iniciarSesion;

    public AutenticacionController(IniciarSesionUseCase iniciarSesion) {
        this.iniciarSesion = iniciarSesion;
    }

    @PostMapping("/login")
    public Mono<ResponseEntity<LoginResponse>> login(@Valid @RequestBody LoginRequest request) {
        return iniciarSesion.ejecutar(request.usuario(), request.clave())
                .map(AutenticacionRestMapper::aResponse)
                .map(ResponseEntity::ok);
    }
}
