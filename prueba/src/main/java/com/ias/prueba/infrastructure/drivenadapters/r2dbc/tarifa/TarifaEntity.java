package com.ias.prueba.infrastructure.drivenadapters.r2dbc.tarifa;

import java.math.BigDecimal;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

/** Fila del tarifario. */
@Table("tarifa")
public record TarifaEntity(
        @Id @Column("cups") String cups,
        @Column("descripcion") String descripcion,
        @Column("tipo_servicio") String tipoServicio,
        @Column("tarifa_unidad") BigDecimal tarifaUnidad) {
}
