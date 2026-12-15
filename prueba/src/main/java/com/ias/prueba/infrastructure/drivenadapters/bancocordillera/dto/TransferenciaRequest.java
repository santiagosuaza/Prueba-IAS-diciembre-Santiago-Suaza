package com.ias.prueba.infrastructure.drivenadapters.bancocordillera.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.ias.prueba.domain.model.pago.Transferencia;
import java.math.BigDecimal;

/** Body del POST /pagos/v2/transferencias (S-12: documento sin tipo, valor entero). toString sin datos sensibles. */
public record TransferenciaRequest(
        @JsonProperty("referencia_cliente") String referenciaCliente,
        @JsonProperty("cuenta_destino") String cuentaDestino,
        @JsonProperty("tipo_cuenta") String tipoCuenta,
        @JsonProperty("documento_titular") String documentoTitular,
        @JsonProperty("valor") BigDecimal valor) {

    public static TransferenciaRequest de(Transferencia t) {
        return new TransferenciaRequest(t.referenciaCliente(), t.cuentaDestino().numero(), t.cuentaDestino().tipo(),
                t.documentoTitular().numero(), t.valor());
    }

    @Override
    public String toString() {
        return "TransferenciaRequest[" + referenciaCliente + "]";
    }
}
