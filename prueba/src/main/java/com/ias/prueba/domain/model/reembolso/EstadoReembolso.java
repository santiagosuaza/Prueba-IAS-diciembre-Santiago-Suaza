package com.ias.prueba.domain.model.reembolso;

/** Estados del reembolso (RN-10). */
public enum EstadoReembolso {
    NEGADO,
    EN_REVISION,
    CERRADO_SIN_PAGO,
    PAGO_EN_PROCESO,
    PAGADO,
    PAGO_RECHAZADO
}
