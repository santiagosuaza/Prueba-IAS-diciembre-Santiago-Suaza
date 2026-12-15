package com.ias.prueba.infrastructure.entrypoints.web.reembolso;

import com.ias.prueba.application.usecase.reembolso.ConsultarReembolsoUseCase;
import com.ias.prueba.application.usecase.reembolso.RadicarReembolsoUseCase;
import com.ias.prueba.application.usecase.reembolso.ResolverRevisionUseCase;
import com.ias.prueba.application.usecase.reembolso.ResultadoRadicacion;
import com.ias.prueba.domain.model.usuario.Usuario;
import com.ias.prueba.infrastructure.entrypoints.web.reembolso.dto.in.RadicarReembolsoRequest;
import com.ias.prueba.infrastructure.entrypoints.web.reembolso.dto.in.ResolverRevisionRequest;
import com.ias.prueba.infrastructure.entrypoints.web.reembolso.dto.out.DetalleReembolsoResponse;
import com.ias.prueba.infrastructure.entrypoints.web.reembolso.dto.out.ReembolsoResponse;
import com.ias.prueba.infrastructure.entrypoints.web.reembolso.mapper.DetalleReembolsoRestMapper;
import com.ias.prueba.infrastructure.entrypoints.web.reembolso.mapper.ReembolsoRestMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/** Endpoints de reembolsos: delgados, solo traducen HTTP ↔ caso de uso. Identidad por X-Usuario (ADR-004). */
@RestController
@RequestMapping("/reembolsos")
public class ReembolsoController {

    private final RadicarReembolsoUseCase radicar;
    private final ConsultarReembolsoUseCase consultar;
    private final ResolverRevisionUseCase revisar;

    public ReembolsoController(RadicarReembolsoUseCase radicar, ConsultarReembolsoUseCase consultar,
                               ResolverRevisionUseCase revisar) {
        this.radicar = radicar;
        this.consultar = consultar;
        this.revisar = revisar;
    }

    /** RF-01: 201 + Location si se creó; 200 si es un reenvío con la misma Idempotency-Key (RN-14). */
    @PostMapping
    public Mono<ResponseEntity<ReembolsoResponse>> radicar(
            Usuario usuario,
            @RequestHeader("Idempotency-Key") @Size(min = 1, max = 100) String idempotencyKey,
            @Valid @RequestBody RadicarReembolsoRequest request) {
        return Mono.just(usuario)
                .flatMap(quien -> radicar.ejecutar(quien, ReembolsoRestMapper.aSolicitud(request), idempotencyKey))
                .map(ReembolsoController::respuestaRadicacion);
    }

    /** RF-02: 404 si no existe, es ajeno (asegurado) o el código está mal formado. */
    @GetMapping("/{reembolso}")
    public Mono<ResponseEntity<DetalleReembolsoResponse>> consultar(
            Usuario usuario,
            @PathVariable("reembolso") String codigo) {
        return Mono.just(usuario)
                .flatMap(quien -> consultar.ejecutar(quien, ReembolsoRestMapper.aId(codigo)))
                .map(DetalleReembolsoRestMapper::aResponse)
                .map(ResponseEntity::ok);
    }

    /** RF-03: solo auditores (403); 409 si no está en revisión; 422 si el valor reconocido es inválido. */
    @PostMapping("/{reembolso}/revision")
    public Mono<ResponseEntity<ReembolsoResponse>> revisar(
            Usuario usuario,
            @PathVariable("reembolso") String codigo,
            @Valid @RequestBody ResolverRevisionRequest request) {
        return Mono.just(usuario)
                .flatMap(quien -> revisar.ejecutar(quien, ReembolsoRestMapper.aId(codigo),
                        ReembolsoRestMapper.aResolucion(request)))
                .map(ReembolsoRestMapper::aResponse)
                .map(ResponseEntity::ok);
    }

    private static ResponseEntity<ReembolsoResponse> respuestaRadicacion(ResultadoRadicacion resultado) {
        ReembolsoResponse cuerpo = ReembolsoRestMapper.aResponse(resultado.reembolso());
        return resultado.nuevo()
                ? ResponseEntity.created(URI.create("/reembolsos/" + cuerpo.reembolso())).body(cuerpo)
                : ResponseEntity.ok(cuerpo);
    }
}
