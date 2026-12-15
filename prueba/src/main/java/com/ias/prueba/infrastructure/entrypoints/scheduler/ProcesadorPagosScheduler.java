package com.ias.prueba.infrastructure.entrypoints.scheduler;

import com.ias.prueba.application.usecase.pago.ProcesarPagosPendientesUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Dispara el procesador de pagos cada banco.intervalo (ADR-005). Devuelve Mono<Void>: Spring (6.1+) se suscribe
 * y, con fixedDelay, el siguiente ciclo empieza cuando termina el anterior (nunca dos ciclos a la vez por pod).
 */
@Component
public class ProcesadorPagosScheduler {

    private static final Logger log = LoggerFactory.getLogger(ProcesadorPagosScheduler.class);

    private final ProcesarPagosPendientesUseCase procesarPagos;

    public ProcesadorPagosScheduler(ProcesarPagosPendientesUseCase procesarPagos) {
        this.procesarPagos = procesarPagos;
    }

    @Scheduled(fixedDelayString = "${banco.intervalo}", initialDelayString = "${banco.intervalo}")
    public Mono<Void> procesar() {
        return procesarPagos.ejecutar()
                .filter(cantidad -> cantidad > 0)
                .doOnNext(cantidad -> log.info("Ciclo de pagos: {} reembolsos actualizados", cantidad))
                .onErrorResume(error -> {
                    log.error("Falló el ciclo de pagos", error);
                    return Mono.empty();
                })
                .then();
    }
}
