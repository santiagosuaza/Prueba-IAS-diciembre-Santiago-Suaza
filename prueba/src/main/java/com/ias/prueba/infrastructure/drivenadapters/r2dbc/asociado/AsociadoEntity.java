package com.ias.prueba.infrastructure.drivenadapters.r2dbc.asociado;

import java.time.LocalDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.PersistenceCreator;
import org.springframework.data.annotation.Transient;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Fila de la tabla asociado. El id lo asigna la aplicación (ASO-NNNN), así que Persistable indica a Spring Data
 * si es INSERT (nuevo = true, al registrar) o UPDATE (nuevo = false, al actualizar o al leer de la BD).
 */
@Table("asociado")
public record AsociadoEntity(
        @Id @Column("id") String id,
        @Column("tipo_documento") String tipoDocumento,
        @Column("documento") String documento,
        @Column("nombres") String nombres,
        @Column("celular") String celular,
        @Column("correo") String correo,
        @Column("pagadora_id") String pagadoraId,
        @Column("fecha_ingreso") LocalDate fechaIngreso,
        @Column("tipo_contrato") String tipoContrato,
        @Column("salario_neto") long salarioNeto,
        @Column("descuentos_vigentes") long descuentosVigentes,
        @Transient boolean nuevo) implements Persistable<String> {

    /** Constructor que usa Spring Data al leer: lo que viene de la BD nunca es nuevo. */
    @PersistenceCreator
    public AsociadoEntity(String id, String tipoDocumento, String documento, String nombres, String celular,
                          String correo, String pagadoraId, LocalDate fechaIngreso, String tipoContrato,
                          long salarioNeto, long descuentosVigentes) {
        this(id, tipoDocumento, documento, nombres, celular, correo, pagadoraId, fechaIngreso, tipoContrato,
                salarioNeto, descuentosVigentes, false);
    }

    @Override
    public String getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return nuevo;
    }
}
