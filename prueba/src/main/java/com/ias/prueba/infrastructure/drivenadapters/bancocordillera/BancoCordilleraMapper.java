package com.ias.prueba.infrastructure.drivenadapters.bancocordillera;

import com.ias.prueba.domain.model.comun.CodigoEnum;
import com.ias.prueba.domain.model.pago.EstadoTransferencia;
import com.ias.prueba.domain.model.pago.PasarelaNoDisponibleException;
import com.ias.prueba.domain.model.pago.ResultadoEnvio;
import com.ias.prueba.domain.model.pago.TipoResultadoEnvio;
import com.ias.prueba.domain.model.pago.TransferenciaConsultada;
import com.ias.prueba.infrastructure.drivenadapters.bancocordillera.dto.RechazoResponse;
import com.ias.prueba.infrastructure.drivenadapters.bancocordillera.dto.TransferenciaAceptadaResponse;
import com.ias.prueba.infrastructure.drivenadapters.bancocordillera.dto.TransferenciaConsultadaResponse;
import java.util.Optional;

/** DTOs del banco → dominio, sin lógica (ADR-002). Un estado desconocido se trata como banco no disponible. */
public final class BancoCordilleraMapper {

    private BancoCordilleraMapper() {
    }

    public static ResultadoEnvio aceptada(TransferenciaAceptadaResponse respuesta) {
        return ResultadoEnvio.aceptada(respuesta.idTransferencia());
    }

    /** 422: referencia_repetida o datos_invalidos (cualquier otro motivo se trata como datos_invalidos). */
    public static ResultadoEnvio rechazo(RechazoResponse respuesta) {
        TipoResultadoEnvio tipo = CodigoEnum.buscar(TipoResultadoEnvio.class, respuesta.motivo())
                .orElse(TipoResultadoEnvio.DATOS_INVALIDOS);
        return ResultadoEnvio.de(tipo);
    }

    public static TransferenciaConsultada consultada(TransferenciaConsultadaResponse respuesta) {
        EstadoTransferencia estado = CodigoEnum.buscar(EstadoTransferencia.class, respuesta.estado())
                .orElseThrow(() -> new PasarelaNoDisponibleException("Estado de transferencia desconocido"));
        return new TransferenciaConsultada(respuesta.idTransferencia(), estado,
                Optional.ofNullable(respuesta.motivo()));
    }
}
