package com.ias.prueba.domain.model.pago;

import com.ias.prueba.domain.model.reembolso.CambioPago;
import com.ias.prueba.domain.model.reembolso.EstadoReembolso;
import com.ias.prueba.domain.model.reembolso.Pago;
import java.util.Objects;
import java.util.Optional;

/** Respuesta del banco al POST: 202 aceptada (con id) o 422 referencia_repetida / datos_invalidos. */
public record ResultadoEnvio(TipoResultadoEnvio tipo, Optional<String> idTransferencia) {

    public static final String MOTIVO_DATOS_INVALIDOS = "datos_invalidos";

    public ResultadoEnvio {
        Objects.requireNonNull(tipo, "tipo");
        Objects.requireNonNull(idTransferencia, "idTransferencia");
    }

    public static ResultadoEnvio aceptada(String idTransferencia) {
        return new ResultadoEnvio(TipoResultadoEnvio.ACEPTADA, Optional.of(idTransferencia));
    }

    public static ResultadoEnvio de(TipoResultadoEnvio tipo) {
        return new ResultadoEnvio(tipo, Optional.empty());
    }

    /**
     * RN-15 / S-13: aceptada o referencia repetida → enviado (sigue pago_en_proceso y se concilia con GET);
     * datos inválidos → pago_rechazado con motivo datos_invalidos (reintentar no lo arregla).
     */
    public CambioPago cambioPago() {
        return switch (tipo) {
            case ACEPTADA, REFERENCIA_REPETIDA -> new CambioPago(EstadoReembolso.PAGO_EN_PROCESO,
                    Pago.enviado(idTransferencia));
            case DATOS_INVALIDOS -> new CambioPago(EstadoReembolso.PAGO_RECHAZADO,
                    new Pago(true, Optional.empty(), Optional.of(MOTIVO_DATOS_INVALIDOS)));
        };
    }
}
