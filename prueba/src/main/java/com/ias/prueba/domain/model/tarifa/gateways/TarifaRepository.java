package com.ias.prueba.domain.model.tarifa.gateways;

import com.ias.prueba.domain.model.tarifa.Tarifa;
import reactor.core.publisher.Mono;

/** Puerto de salida del tarifario (solo lectura). */
public interface TarifaRepository {

    /** Vacío si el CUPS no está en el tarifario (RN-05). */
    Mono<Tarifa> buscarPorCups(String cups);
}
