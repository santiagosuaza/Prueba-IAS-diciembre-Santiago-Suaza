package com.ias.prueba.infrastructure.entrypoint.rest;

import com.ias.prueba.application.usecase.RadicarSolicitudUseCase;
import com.ias.prueba.infrastructure.entrypoint.rest.dto.in.RadicarSolicitudRequest;
import com.ias.prueba.infrastructure.entrypoint.rest.dto.out.SolicitudRadicadaResponse;
import com.ias.prueba.infrastructure.entrypoint.rest.mapper.SolicitudRestMapper;
import com.ias.prueba.infrastructure.security.AnalistaAutenticado;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/** Endpoints de solicitudes (Anexo C). Delgado: DTO → mapper → caso de uso → mapper → respuesta. */
@RestController
@RequestMapping("/solicitudes")
public class SolicitudController {

    private final RadicarSolicitudUseCase radicarSolicitud;
    private final AnalistaAutenticado analistaAutenticado;

    public SolicitudController(RadicarSolicitudUseCase radicarSolicitud, AnalistaAutenticado analistaAutenticado) {
        this.radicarSolicitud = radicarSolicitud;
        this.analistaAutenticado = analistaAutenticado;
    }

    /** RF-01: 201 + Location /solicitudes/{id}. */
    @PostMapping
    public Mono<ResponseEntity<SolicitudRadicadaResponse>> radicar(@Valid @RequestBody RadicarSolicitudRequest request) {
        return analistaAutenticado.obtener()
                .flatMap(analista -> radicarSolicitud.ejecutar(SolicitudRestMapper.aComando(request), analista))
                .map(SolicitudRestMapper::aRadicadaResponse)
                .map(respuesta -> ResponseEntity.created(URI.create("/solicitudes/" + respuesta.id())).body(respuesta));
    }
}
