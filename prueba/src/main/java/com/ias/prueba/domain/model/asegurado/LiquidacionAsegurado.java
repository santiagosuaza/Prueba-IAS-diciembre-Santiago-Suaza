package com.ias.prueba.domain.model.asegurado;

import com.ias.prueba.domain.model.reembolso.Liquidacion;
import java.util.Objects;

/** Resultado de liquidar: los valores del reembolso y el asegurado con el deducible consumido actualizado. */
public record LiquidacionAsegurado(Liquidacion liquidacion, Asegurado asegurado) {

    public LiquidacionAsegurado {
        Objects.requireNonNull(liquidacion, "liquidacion");
        Objects.requireNonNull(asegurado, "asegurado");
    }
}
