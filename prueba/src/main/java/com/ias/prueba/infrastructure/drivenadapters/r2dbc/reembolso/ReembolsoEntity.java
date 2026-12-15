package com.ias.prueba.infrastructure.drivenadapters.r2dbc.reembolso;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Fila de la tabla reembolso. id null al insertar (AUTO_INCREMENT). version es Long: null = fila nueva (INSERT),
 * con valor = UPDATE ... WHERE version = ? (bloqueo optimista; si no coincide, OptimisticLockingFailureException).
 */
@Table("reembolso")
public record ReembolsoEntity(
        @Id @Column("id") Long id,
        @Column("asegurado") String asegurado,
        @Column("idempotency_key") String idempotencyKey,
        @Column("cufe") String cufe,
        @Column("nit_prestador") String nitPrestador,
        @Column("cups") String cups,
        @Column("cantidad") Integer cantidad,
        @Column("diagnostico") String diagnostico,
        @Column("fecha_servicio") LocalDate fechaServicio,
        @Column("fecha_factura") LocalDate fechaFactura,
        @Column("fecha_radicacion") LocalDate fechaRadicacion,
        @Column("valor_pagado") BigDecimal valorPagado,
        @Column("decision") String decision,
        @Column("motivo") String motivo,
        @Column("valor_reconocido") BigDecimal valorReconocido,
        @Column("deducible_aplicado") BigDecimal deducibleAplicado,
        @Column("coaseguro") BigDecimal coaseguro,
        @Column("valor_a_pagar") BigDecimal valorAPagar,
        @Column("estado") String estado,
        @Column("pago_enviado") Boolean pagoEnviado,
        @Column("id_transferencia") String idTransferencia,
        @Column("motivo_pago") String motivoPago,
        @Version @Column("version") Long version) {

    /** Sin diagnóstico ni datos de la factura: nunca deben llegar a los logs (RNF-05). */
    @Override
    public String toString() {
        return "ReembolsoEntity[" + id + ", " + estado + "]";
    }
}
