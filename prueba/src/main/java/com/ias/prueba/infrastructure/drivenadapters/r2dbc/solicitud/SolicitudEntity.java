package com.ias.prueba.infrastructure.drivenadapters.r2dbc.solicitud;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Fila de la tabla solicitud: la foto de la oferta al radicar (S-14). Las solicitudes nunca se modifican y el id
 * lo asigna la aplicación (SOL-AA-NNNNNN), así que siempre es INSERT. radicada va en UTC.
 */
@Table("solicitud")
public record SolicitudEntity(
        @Id @Column("id") String id,
        @Column("asociado_id") String asociadoId,
        @Column("agencia") String agencia,
        @Column("analista") String analista,
        @Column("pagadora_id") String pagadoraId,
        @Column("monto") long monto,
        @Column("plazo_meses") int plazoMeses,
        @Column("segmento_aplicado") String segmentoAplicado,
        @Column("tasa_mensual") BigDecimal tasaMensual,
        @Column("cuota_capital_interes") long cuotaCapitalInteres,
        @Column("seguro_vida_deudor") long seguroVidaDeudor,
        @Column("cuota_total") long cuotaTotal,
        @Column("total_a_pagar") long totalAPagar,
        @Column("compromiso") BigDecimal compromiso,
        @Column("advertencias") String advertencias,
        @Column("radicada") LocalDateTime radicada,
        @Column("vence") LocalDate vence) implements Persistable<String> {

    @Override
    public String getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return true;
    }
}
