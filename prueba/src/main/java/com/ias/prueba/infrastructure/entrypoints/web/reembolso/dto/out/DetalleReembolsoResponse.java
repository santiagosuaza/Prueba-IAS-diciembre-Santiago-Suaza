package com.ias.prueba.infrastructure.entrypoints.web.reembolso.dto.out;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * GET /reembolsos/{reembolso} (RF-02). Documento y cuenta siempre enmascarados; el diagnóstico solo para el auditor
 * y el asegurado dueño (RN-12). Los campos nulos no se envían.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DetalleReembolsoResponse(
        @JsonProperty("reembolso") String reembolso,
        @JsonProperty("asegurado") String asegurado,
        @JsonProperty("documento") String documento,
        @JsonProperty("cufe") String cufe,
        @JsonProperty("nit_prestador") String nitPrestador,
        @JsonProperty("cups") String cups,
        @JsonProperty("cantidad") int cantidad,
        @JsonProperty("diagnostico") String diagnostico,
        @JsonProperty("fecha_servicio") LocalDate fechaServicio,
        @JsonProperty("fecha_factura") LocalDate fechaFactura,
        @JsonProperty("fecha_radicacion") LocalDate fechaRadicacion,
        @JsonProperty("valor_pagado") BigDecimal valorPagado,
        @JsonProperty("decision") String decision,
        @JsonProperty("motivo") String motivo,
        @JsonProperty("estado") String estado,
        @JsonProperty("liquidacion") LiquidacionResponse liquidacion,
        @JsonProperty("pago") PagoResponse pago) {

    /** Valores liquidados; ausente mientras el reembolso está en revisión. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record LiquidacionResponse(
            @JsonProperty("valor_reconocido") BigDecimal valorReconocido,
            @JsonProperty("deducible_aplicado") BigDecimal deducibleAplicado,
            @JsonProperty("coaseguro") BigDecimal coaseguro,
            @JsonProperty("valor_a_pagar") BigDecimal valorAPagar) {
    }

    /** Cuenta de destino (enmascarada) y estado del pago; referencia_cliente solo si hay valor a pagar. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record PagoResponse(
            @JsonProperty("referencia_cliente") String referenciaCliente,
            @JsonProperty("id_transferencia") String idTransferencia,
            @JsonProperty("cuenta_destino") String cuentaDestino,
            @JsonProperty("tipo_cuenta") String tipoCuenta,
            @JsonProperty("motivo_rechazo") String motivoRechazo) {
    }

    /** Sin diagnóstico: nunca debe llegar a los logs (RNF-05). */
    @Override
    public String toString() {
        return "DetalleReembolsoResponse[" + reembolso + ", " + estado + "]";
    }
}
