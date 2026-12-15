package com.ias.prueba.domain.model.pago;

import com.ias.prueba.domain.model.reembolso.CambioPago;
import com.ias.prueba.domain.model.reembolso.EstadoReembolso;
import com.ias.prueba.domain.model.reembolso.Pago;
import java.util.Objects;
import java.util.Optional;

/** Una transferencia según el GET del banco: estado y, si fue rechazada, el motivo. */
public record TransferenciaConsultada(String idTransferencia, EstadoTransferencia estado, Optional<String> motivo) {

    public TransferenciaConsultada {
        Objects.requireNonNull(idTransferencia, "idTransferencia");
        Objects.requireNonNull(estado, "estado");
        Objects.requireNonNull(motivo, "motivo");
    }

    /**
     * RN-17: exitosa → pagado; rechazada → pago_rechazado con el motivo; en_proceso → sin cambio (vacío), se
     * vuelve a consultar en el siguiente ciclo.
     */
    public Optional<CambioPago> cambioPago(Pago actual) {
        return switch (estado) {
            case EXITOSA -> Optional.of(new CambioPago(EstadoReembolso.PAGADO,
                    actual.conciliado(idTransferencia, Optional.empty())));
            case RECHAZADA -> Optional.of(new CambioPago(EstadoReembolso.PAGO_RECHAZADO,
                    actual.conciliado(idTransferencia, motivo.or(() -> Optional.of("rechazada")))));
            case EN_PROCESO -> Optional.empty();
        };
    }
}
