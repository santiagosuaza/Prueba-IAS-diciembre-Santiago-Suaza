package com.ias.prueba.domain.model.pago;

/**
 * RN-16: el banco no respondió a tiempo (timeout, conexión, 5xx o 429). No es un error de negocio: el reembolso
 * sigue en pago_en_proceso y el siguiente ciclo reintenta con la misma referencia (RN-15).
 */
public class PasarelaNoDisponibleException extends RuntimeException {

    public PasarelaNoDisponibleException(String mensaje) {
        super(mensaje);
    }

    public PasarelaNoDisponibleException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
