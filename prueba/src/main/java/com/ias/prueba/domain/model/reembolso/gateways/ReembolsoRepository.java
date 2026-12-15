package com.ias.prueba.domain.model.reembolso.gateways;

import com.ias.prueba.domain.model.reembolso.Cufe;
import com.ias.prueba.domain.model.reembolso.Reembolso;
import reactor.core.publisher.Mono;

/** Puerto de salida del reembolso. */
public interface ReembolsoRepository {

    /** Inserta (id vacío) o actualiza con bloqueo optimista; devuelve el reembolso con id y versión. */
    Mono<Reembolso> guardar(Reembolso reembolso);

    Mono<Reembolso> buscarPorId(long id);

    /** RN-01: búsqueda por igualdad sobre el CUFE normalizado. */
    Mono<Reembolso> buscarPorCufe(Cufe cufe);

    /** RN-14: reembolso ya creado por el mismo asegurado con la misma Idempotency-Key. */
    Mono<Reembolso> buscarPorIdempotencia(String codigoAsegurado, String idempotencyKey);
}
