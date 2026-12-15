package com.ias.prueba.domain.model.reembolso;

import java.util.Objects;
import java.util.Optional;

/** Estado del pago ante el banco: si ya se envió, el id de la transferencia y el motivo de rechazo. */
public record Pago(boolean enviado, Optional<String> idTransferencia, Optional<String> motivoRechazo) {

    public Pago {
        Objects.requireNonNull(idTransferencia, "idTransferencia");
        Objects.requireNonNull(motivoRechazo, "motivoRechazo");
    }

    /** Pago aún no enviado al banco (lo envía después el procesador, ADR-005). */
    public static Pago pendiente() {
        return new Pago(false, Optional.empty(), Optional.empty());
    }
}
