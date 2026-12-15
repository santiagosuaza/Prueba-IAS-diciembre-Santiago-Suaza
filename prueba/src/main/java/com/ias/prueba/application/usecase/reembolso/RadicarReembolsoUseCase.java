package com.ias.prueba.application.usecase.reembolso;

import com.ias.prueba.domain.exception.FacturaRepetidaException;
import com.ias.prueba.domain.exception.NoEncontradoException;
import com.ias.prueba.domain.model.asegurado.Asegurado;
import com.ias.prueba.domain.model.asegurado.gateways.AseguradoRepository;
import com.ias.prueba.domain.model.reembolso.SolicitudRadicacion;
import com.ias.prueba.domain.model.reembolso.gateways.ReembolsoRepository;
import com.ias.prueba.domain.model.reembolso.reglas.ContextoRadicacion;
import com.ias.prueba.domain.model.reembolso.reglas.EvaluadorRadicacion;
import com.ias.prueba.domain.model.reembolso.reglas.RadicacionResuelta;
import com.ias.prueba.domain.model.tarifa.Tarifa;
import com.ias.prueba.domain.model.tarifa.gateways.TarifaRepository;
import com.ias.prueba.domain.model.usuario.Usuario;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;

/**
 * RF-01: radica una factura. Bloquea al asegurado (FOR UPDATE, ADR-009) para que dos facturas suyas en paralelo
 * no consuman el mismo saldo de deducible; idempotente por Idempotency-Key (RN-14) y sin CUFE repetido (RN-01).
 */
@Service
public class RadicarReembolsoUseCase {

    private static final Logger log = LoggerFactory.getLogger(RadicarReembolsoUseCase.class);

    private final AseguradoRepository asegurados;
    private final TarifaRepository tarifas;
    private final ReembolsoRepository reembolsos;
    private final EvaluadorRadicacion evaluador;
    private final Clock clock;

    public RadicarReembolsoUseCase(AseguradoRepository asegurados, TarifaRepository tarifas,
                                   ReembolsoRepository reembolsos, EvaluadorRadicacion evaluador, Clock clock) {
        this.asegurados = asegurados;
        this.tarifas = tarifas;
        this.reembolsos = reembolsos;
        this.evaluador = evaluador;
        this.clock = clock;
    }

    @Transactional
    public Mono<ResultadoRadicacion> ejecutar(Usuario usuario, SolicitudRadicacion solicitud, String idempotencyKey) {
        String codigoAsegurado = solicitud.codigoAsegurado();
        return Mono.fromRunnable(() -> usuario.exigirAseguradoPropio(codigoAsegurado))
                .then(Mono.defer(() -> asegurados.buscarParaActualizar(codigoAsegurado)))
                .switchIfEmpty(Mono.error(() -> new NoEncontradoException(
                        "ASEGURADO_NO_ENCONTRADO", "El asegurado no existe")))
                .flatMap(asegurado -> radicarUnaVez(asegurado, solicitud, idempotencyKey));
    }

    /** RN-14: la misma clave devuelve el reembolso ya creado (si es la misma factura) sin volver a liquidar. */
    private Mono<ResultadoRadicacion> radicarUnaVez(Asegurado asegurado, SolicitudRadicacion solicitud,
                                                    String idempotencyKey) {
        return reembolsos.buscarPorIdempotencia(asegurado.codigo(), idempotencyKey)
                .map(existente -> new ResultadoRadicacion(existente.confirmarReenvio(solicitud.cufe()), false))
                .switchIfEmpty(Mono.defer(() -> radicarFacturaNueva(asegurado, solicitud, idempotencyKey)));
    }

    /** RN-01: una factura (CUFE) solo se radica una vez. */
    private Mono<ResultadoRadicacion> radicarFacturaNueva(Asegurado asegurado, SolicitudRadicacion solicitud,
                                                          String idempotencyKey) {
        return reembolsos.buscarPorCufe(solicitud.cufe())
                .flatMap(existente -> Mono.<ResultadoRadicacion>error(
                        new FacturaRepetidaException(existente.codigo())))
                .switchIfEmpty(Mono.defer(() -> tarifaDe(solicitud.cups())
                        .flatMap(tarifa -> decidirYGuardar(asegurado, solicitud, idempotencyKey, tarifa))));
    }

    /** RN-05: un CUPS fuera del tarifario no es error; lo decide la regla de tarifa. */
    private Mono<Optional<Tarifa>> tarifaDe(String cups) {
        return tarifas.buscarPorCups(cups).map(Optional::of).defaultIfEmpty(Optional.empty());
    }

    private Mono<ResultadoRadicacion> decidirYGuardar(Asegurado asegurado, SolicitudRadicacion solicitud,
                                                      String idempotencyKey, Optional<Tarifa> tarifa) {
        var contexto = new ContextoRadicacion(solicitud, idempotencyKey, asegurado, tarifa, LocalDate.now(clock));
        RadicacionResuelta resuelta = evaluador.resolver(contexto);
        return Mono.justOrEmpty(resuelta.aseguradoActualizado())
                .flatMap(asegurados::actualizarDeducible)
                .then(Mono.defer(() -> reembolsos.guardar(resuelta.reembolso())))
                .doOnNext(guardado -> log.info("Reembolso radicado reembolso={} decision={} estado={}",
                        guardado.codigo(), guardado.decision(), guardado.estado()))
                .map(guardado -> new ResultadoRadicacion(guardado, true));
    }
}
