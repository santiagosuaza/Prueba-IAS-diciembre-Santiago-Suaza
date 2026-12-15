package com.ias.prueba.infrastructure.drivenadapters.r2dbc.asegurado;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

/** Fila de la tabla asegurado. No sale de infraestructura: el adaptador la convierte en Asegurado. */
@Table("asegurado")
public record AseguradoEntity(
        @Id @Column("asegurado") String asegurado,
        @Column("tipo_documento") String tipoDocumento,
        @Column("numero_documento") String numeroDocumento,
        @Column("nombre") String nombre,
        @Column("poliza") String poliza,
        @Column("plan") String plan,
        @Column("inicio_vigencia") LocalDate inicioVigencia,
        @Column("fin_vigencia") LocalDate finVigencia,
        @Column("estado") String estado,
        @Column("deducible_consumido") BigDecimal deducibleConsumido,
        @Column("deducible_consumido_anterior") BigDecimal deducibleConsumidoAnterior,
        @Column("tipo_cuenta") String tipoCuenta,
        @Column("numero_cuenta") String numeroCuenta) {

    @Override
    public String toString() {
        return "AseguradoEntity[" + asegurado + "]";
    }
}
