package com.ias.prueba.infrastructure.entrypoints.web.solicitud;

import com.ias.prueba.application.usecase.solicitud.ConsultarSolicitudUseCase;
import com.ias.prueba.application.usecase.solicitud.RadicarSolicitudUseCase;
import com.ias.prueba.infrastructure.entrypoints.web.solicitud.dto.in.RadicarSolicitudRequest;
import com.ias.prueba.infrastructure.entrypoints.web.solicitud.dto.out.SolicitudRadicadaResponse;
import com.ias.prueba.infrastructure.entrypoints.web.solicitud.dto.out.SolicitudResponse;
import com.ias.prueba.infrastructure.entrypoints.web.solicitud.mapper.ConsultaSolicitudRestMapper;
import com.ias.prueba.infrastructure.entrypoints.web.solicitud.mapper.SolicitudRestMapper;
import com.ias.prueba.infrastructure.security.AnalistaAutenticado;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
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
    private final ConsultarSolicitudUseCase consultarSolicitud;
    private final AnalistaAutenticado analistaAutenticado;

    public SolicitudController(RadicarSolicitudUseCase radicarSolicitud, ConsultarSolicitudUseCase consultarSolicitud,
                               AnalistaAutenticado analistaAutenticado) {
        this.radicarSolicitud = radicarSolicitud;
        this.consultarSolicitud = consultarSolicitud;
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

    /** RF-02: 200 con la solicitud; 404 igual si no existe, es de otra agencia o el id está mal formado (RN-11). */
    @GetMapping("/{id}")
    public Mono<ResponseEntity<SolicitudResponse>> consultar(@PathVariable String id) {
        return analistaAutenticado.obtener()
                .flatMap(analista -> consultarSolicitud.ejecutar(id, analista))
                .map(ConsultaSolicitudRestMapper::aResponse)
                .map(ResponseEntity::ok);
    }
}
