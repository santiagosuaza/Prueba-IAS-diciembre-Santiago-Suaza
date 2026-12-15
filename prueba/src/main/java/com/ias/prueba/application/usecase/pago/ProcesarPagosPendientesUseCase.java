package com.ias.prueba.application.usecase.pago;

import com.ias.prueba.domain.exception.NegocioException;
import com.ias.prueba.domain.exception.NoEncontradoException;
import com.ias.prueba.domain.model.asegurado.gateways.AseguradoRepository;
import com.ias.prueba.domain.model.pago.PasarelaNoDisponibleException;
import com.ias.prueba.domain.model.pago.Transferencia;
import com.ias.prueba.domain.model.pago.gateways.BancoPagosGateway;
import com.ias.prueba.domain.model.reembolso.Reembolso;
import com.ias.prueba.domain.model.reembolso.gateways.ReembolsoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * RF-07 / RN-15 a RN-17: envía y concilia los pagos pendientes, uno a uno (concatMap + pausa, ≤ 4 req/s).
 * Sin @Transactional a propósito: nunca se llama al banco dentro de una transacción de BD (ADR-005); cada
 * reembolso se guarda por separado con su @Version. Un fallo del banco deja el reembolso igual para el siguiente
 * ciclo, que reintenta con la misma referencia_cliente. Devuelve cuántos reembolsos cambiaron.
 */
@Service
public class ProcesarPagosPendientesUseCase {

    private static final Logger log = LoggerFactory.getLogger(ProcesarPagosPendientesUseCase.class);

    private final ReembolsoRepository reembolsos;
    private final AseguradoRepository asegurados;
    private final BancoPagosGateway banco;
    private final ParametrosPagos parametros;

    public ProcesarPagosPendientesUseCase(ReembolsoRepository reembolsos, AseguradoRepository asegurados,
                                          BancoPagosGateway banco, ParametrosPagos parametros) {
        this.reembolsos = reembolsos;
        this.asegurados = asegurados;
        this.banco = banco;
        this.parametros = parametros;
    }

    public Mono<Long> ejecutar() {
        return reembolsos.buscarPagosPendientes(parametros.lote())
                .delayElements(parametros.pausaEntrePagos())
                .concatMap(this::procesar)
                .count();
    }

    private Mono<Reembolso> procesar(Reembolso reembolso) {
        Mono<Reembolso> paso = reembolso.pago().enviado() ? conciliar(reembolso) : enviar(reembolso);
        return paso
                .doOnNext(r -> log.info("Pago actualizado reembolso={} estado={}", r.codigo(), r.estado()))
                .onErrorResume(PasarelaNoDisponibleException.class, error -> {
                    log.warn("Banco no disponible, se reintenta en el siguiente ciclo reembolso={} causa={}",
                            reembolso.codigo(), error.getMessage());
                    return Mono.empty();
                })
                .onErrorResume(NegocioException.class, error -> {
                    log.warn("Pago no procesado por regla de negocio reembolso={} codigo={}",
                            reembolso.codigo(), error.codigo());
                    return Mono.empty();
                })
                .onErrorResume(error -> {
                    log.error("No se pudo procesar el pago reembolso={}", reembolso.codigo(), error);
                    return Mono.empty();
                });
    }

    /** RN-15: misma referencia en cada intento; 202 o referencia_repetida → enviado; datos_invalidos → rechazado. */
    private Mono<Reembolso> enviar(Reembolso reembolso) {
        String codigoAsegurado = reembolso.solicitud().codigoAsegurado();
        return asegurados.buscar(codigoAsegurado)
                .switchIfEmpty(Mono.error(() -> new NoEncontradoException(
                        "ASEGURADO_NO_ENCONTRADO", "El asegurado del reembolso no existe")))
                .map(titular -> Transferencia.para(reembolso, titular))
                .flatMap(banco::enviar)
                .map(resultado -> resultado.cambioPago().aplicarA(reembolso))
                .flatMap(reembolsos::guardar);
    }

    /** RN-17: exitosa → pagado; rechazada → pago_rechazado; en_proceso o sin transferencias → sin cambios. */
    private Mono<Reembolso> conciliar(Reembolso reembolso) {
        return banco.consultar(reembolso.referenciaCliente())
                .next()
                .flatMap(consultada -> Mono.justOrEmpty(consultada.cambioPago(reembolso.pago())))
                .map(cambio -> cambio.aplicarA(reembolso))
                .flatMap(reembolsos::guardar);
    }
}
