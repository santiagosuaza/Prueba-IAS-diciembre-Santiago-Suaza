package com.ias.prueba.domain.model.pago;

/** Resultados posibles del envío de una transferencia (contrato del Banco Cordillera). */
public enum TipoResultadoEnvio {
    ACEPTADA,
    REFERENCIA_REPETIDA,
    DATOS_INVALIDOS
}
