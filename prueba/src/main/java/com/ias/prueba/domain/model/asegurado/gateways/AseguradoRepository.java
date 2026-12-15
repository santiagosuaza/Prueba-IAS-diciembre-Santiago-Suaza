package com.ias.prueba.domain.model.asegurado.gateways;

import com.ias.prueba.domain.model.asegurado.Asegurado;
import reactor.core.publisher.Mono;

/** Puerto de salida del asegurado (dueño del saldo de deducible). */
public interface AseguradoRepository {

    /** Lectura simple (consulta). Vacío si no existe. */
    Mono<Asegurado> buscar(String codigo);

    /** Lectura con bloqueo de fila (FOR UPDATE) dentro de la transacción del caso de uso (ADR-009). */
    Mono<Asegurado> buscarParaActualizar(String codigo);

    /** Persiste el deducible consumido (actual y anterior) del asegurado. */
    Mono<Asegurado> actualizarDeducible(Asegurado asegurado);
}
