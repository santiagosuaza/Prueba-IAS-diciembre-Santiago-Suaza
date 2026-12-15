package com.ias.prueba.application.usecase.pago;

import java.time.Duration;
import java.util.Objects;

/** Ritmo del procesador: cuántos reembolsos por ciclo y la pausa entre uno y otro (≤ 4 req/s, RNF-07). */
public record ParametrosPagos(int lote, Duration pausaEntrePagos) {

    public ParametrosPagos {
        Objects.requireNonNull(pausaEntrePagos, "pausaEntrePagos");
        if (lote <= 0) {
            throw new IllegalArgumentException("banco.lote debe ser mayor que 0");
        }
    }
}
