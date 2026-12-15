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

    /** RN-15: el banco ya tiene la transferencia (202, o 422 referencia_repetida sin id); ya no se reenvía. */
    public static Pago enviado(Optional<String> idTransferencia) {
        return new Pago(true, idTransferencia, Optional.empty());
    }

    /** RN-17: copia con el id que reporta la conciliación (si el envío no lo trajo) y el motivo de rechazo. */
    public Pago conciliado(String id, Optional<String> motivo) {
        return new Pago(true, idTransferencia.or(() -> Optional.of(id)), motivo);
    }
}
