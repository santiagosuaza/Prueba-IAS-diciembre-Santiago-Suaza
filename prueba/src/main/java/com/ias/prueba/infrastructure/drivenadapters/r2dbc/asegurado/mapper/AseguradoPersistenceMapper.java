package com.ias.prueba.infrastructure.drivenadapters.r2dbc.asegurado.mapper;

import com.ias.prueba.domain.model.asegurado.Asegurado;
import com.ias.prueba.domain.model.asegurado.Cuenta;
import com.ias.prueba.domain.model.asegurado.Documento;
import com.ias.prueba.domain.model.asegurado.Plan;
import com.ias.prueba.domain.model.asegurado.Vigencia;
import com.ias.prueba.domain.model.comun.CodigoEnum;
import com.ias.prueba.infrastructure.drivenadapters.r2dbc.asegurado.AseguradoEntity;
import java.util.Optional;

/** Fila → dominio, sin lógica (ADR-002). El asegurado solo se lee; el deducible se escribe con un UPDATE. */
public final class AseguradoPersistenceMapper {

    private AseguradoPersistenceMapper() {
    }

    public static Asegurado aDominio(AseguradoEntity fila) {
        Plan plan = CodigoEnum.buscar(Plan.class, fila.plan())
                .orElseThrow(() -> new IllegalStateException("Plan desconocido en la BD"));
        return new Asegurado(fila.asegurado(), new Documento(fila.tipoDocumento(), fila.numeroDocumento()),
                fila.nombre(), fila.poliza(), plan, new Vigencia(fila.inicioVigencia(), fila.finVigencia()),
                fila.estado(), fila.deducibleConsumido(), Optional.ofNullable(fila.deducibleConsumidoAnterior()),
                new Cuenta(fila.tipoCuenta(), fila.numeroCuenta()));
    }
}
