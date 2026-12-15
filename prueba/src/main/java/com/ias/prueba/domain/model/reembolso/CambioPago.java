package com.ias.prueba.domain.model.reembolso;

import com.ias.prueba.domain.exception.ConflictoException;
import java.util.Objects;

/**
 * RN-10 / RN-17: el estado y el pago que debe quedar en el reembolso tras una respuesta del banco. Vive fuera de
 * Reembolso para que el agregado no pase de 10 métodos (mismo patrón que ResolucionRevision, ADR-022).
 */
public record CambioPago(EstadoReembolso estado, Pago pago) {

    public CambioPago {
        Objects.requireNonNull(estado, "estado");
        Objects.requireNonNull(pago, "pago");
    }

    /** Solo un reembolso pago_en_proceso cambia por el banco; devuelve la copia con el nuevo estado y pago. */
    public Reembolso aplicarA(Reembolso r) {
        if (r.estado() != EstadoReembolso.PAGO_EN_PROCESO) {
            throw new ConflictoException("REEMBOLSO_NO_EN_PAGO", "El reembolso no está en pago_en_proceso");
        }
        return new Reembolso(r.id(), r.solicitud(), r.idempotencyKey(), r.fechaRadicacion(), r.decision(),
                r.motivo(), r.liquidacion(), estado, pago, r.version());
    }
}
