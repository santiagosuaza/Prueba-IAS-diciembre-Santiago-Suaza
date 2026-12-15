package com.ias.prueba.domain.model.asegurado;

import com.ias.prueba.domain.model.tarifa.TipoServicio;
import java.math.BigDecimal;
import java.util.Set;

/** Planes con sus datos (deducible anual, % de coaseguro, servicios cubiertos): sin switch (ADR-010). */
public enum Plan {
    ESENCIAL(new BigDecimal("400000"), new BigDecimal("0.20"),
            Set.of(TipoServicio.CONSULTA_ESPECIALISTA, TipoServicio.LABORATORIO, TipoServicio.IMAGENOLOGIA)),
    PLUS(new BigDecimal("200000"), new BigDecimal("0.10"),
            Set.of(TipoServicio.CONSULTA_ESPECIALISTA, TipoServicio.LABORATORIO, TipoServicio.IMAGENOLOGIA,
                    TipoServicio.TERAPIA));

    private final BigDecimal deducibleAnual;
    private final BigDecimal porcentajeCoaseguro;
    private final Set<TipoServicio> cubiertos;

    Plan(BigDecimal deducibleAnual, BigDecimal porcentajeCoaseguro, Set<TipoServicio> cubiertos) {
        this.deducibleAnual = deducibleAnual;
        this.porcentajeCoaseguro = porcentajeCoaseguro;
        this.cubiertos = cubiertos;
    }

    /** RN-04. */
    public boolean cubre(TipoServicio tipoServicio) {
        return cubiertos.contains(tipoServicio);
    }

    public BigDecimal deducibleAnual() {
        return deducibleAnual;
    }

    public BigDecimal porcentajeCoaseguro() {
        return porcentajeCoaseguro;
    }
}
