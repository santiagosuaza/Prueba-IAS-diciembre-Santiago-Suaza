package com.ias.prueba.infrastructure.drivenadapters.r2dbc.tarifa.mapper;

import com.ias.prueba.domain.model.comun.CodigoEnum;
import com.ias.prueba.domain.model.tarifa.Tarifa;
import com.ias.prueba.domain.model.tarifa.TipoServicio;
import com.ias.prueba.infrastructure.drivenadapters.r2dbc.tarifa.TarifaEntity;

/** Fila → dominio, sin lógica (ADR-002). */
public final class TarifaPersistenceMapper {

    private TarifaPersistenceMapper() {
    }

    public static Tarifa aDominio(TarifaEntity fila) {
        TipoServicio tipo = CodigoEnum.buscar(TipoServicio.class, fila.tipoServicio())
                .orElseThrow(() -> new IllegalStateException("Tipo de servicio desconocido en la BD"));
        return new Tarifa(fila.cups(), fila.descripcion(), tipo, fila.tarifaUnidad());
    }
}
