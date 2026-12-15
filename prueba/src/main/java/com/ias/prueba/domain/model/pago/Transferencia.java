package com.ias.prueba.domain.model.pago;

import com.ias.prueba.domain.model.asegurado.Asegurado;
import com.ias.prueba.domain.model.asegurado.Cuenta;
import com.ias.prueba.domain.model.asegurado.Documento;
import com.ias.prueba.domain.model.reembolso.Liquidacion;
import com.ias.prueba.domain.model.reembolso.Reembolso;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Orden de pago hacia el banco. RN-15: la referencia es "RE" + número, alfanumérica y de máximo 20 caracteres,
 * siempre la misma para el mismo reembolso. Cuenta y documento nunca salen completos en toString (RNF-05).
 */
public record Transferencia(String referenciaCliente, Cuenta cuentaDestino, Documento documentoTitular,
                            BigDecimal valor) {

    private static final Pattern REFERENCIA = Pattern.compile("^[A-Za-z0-9]{1,20}$");

    public Transferencia {
        Objects.requireNonNull(referenciaCliente, "referenciaCliente");
        Objects.requireNonNull(cuentaDestino, "cuentaDestino");
        Objects.requireNonNull(documentoTitular, "documentoTitular");
        Objects.requireNonNull(valor, "valor");
        if (!REFERENCIA.matcher(referenciaCliente).matches()) {
            throw new IllegalArgumentException("referencia_cliente inválida para el banco");
        }
        if (valor.signum() <= 0) {
            throw new IllegalArgumentException("El valor de la transferencia debe ser mayor que 0");
        }
    }

    /** Transferencia del valor a pagar del reembolso a la cuenta del titular. */
    public static Transferencia para(Reembolso reembolso, Asegurado titular) {
        BigDecimal valor = reembolso.liquidacion().map(Liquidacion::valorAPagar)
                .orElseThrow(() -> new IllegalStateException("Reembolso sin liquidación"));
        return new Transferencia(reembolso.referenciaCliente(), titular.cuenta(), titular.documento(), valor);
    }

    @Override
    public String toString() {
        return "Transferencia[" + referenciaCliente + ", cuenta=" + cuentaDestino.enmascarado() + "]";
    }
}
