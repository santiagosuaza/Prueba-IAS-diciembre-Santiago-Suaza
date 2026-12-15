package com.ias.prueba.infrastructure.entrypoints.web.reembolso.mapper;

import com.ias.prueba.application.usecase.reembolso.DetalleReembolso;
import com.ias.prueba.domain.model.asegurado.Asegurado;
import com.ias.prueba.domain.model.comun.CodigoEnum;
import com.ias.prueba.domain.model.reembolso.Liquidacion;
import com.ias.prueba.domain.model.reembolso.Reembolso;
import com.ias.prueba.domain.model.reembolso.SolicitudRadicacion;
import com.ias.prueba.infrastructure.entrypoints.web.reembolso.dto.out.DetalleReembolsoResponse;
import com.ias.prueba.infrastructure.entrypoints.web.reembolso.dto.out.DetalleReembolsoResponse.LiquidacionResponse;
import com.ias.prueba.infrastructure.entrypoints.web.reembolso.dto.out.DetalleReembolsoResponse.PagoResponse;

/** DetalleReembolso → respuesta del GET, sin lógica (ADR-002): enmascara con los métodos del dominio (RN-12). */
public final class DetalleReembolsoRestMapper {

    private DetalleReembolsoRestMapper() {
    }

    public static DetalleReembolsoResponse aResponse(DetalleReembolso detalle) {
        Reembolso reembolso = detalle.reembolso();
        SolicitudRadicacion s = reembolso.solicitud();
        String diagnostico = detalle.verDiagnostico() ? s.diagnostico().codigo() : null;
        return new DetalleReembolsoResponse(reembolso.codigo(), s.codigoAsegurado(),
                detalle.asegurado().documento().enmascarado(), s.cufe().valor(), s.nitPrestador(), s.cups(),
                s.cantidad(), diagnostico, s.fechaServicio(), s.fechaFactura(), reembolso.fechaRadicacion(),
                s.valorPagado(), CodigoEnum.codigo(reembolso.decision()), reembolso.motivo(),
                CodigoEnum.codigo(reembolso.estado()),
                reembolso.liquidacion().map(DetalleReembolsoRestMapper::aLiquidacion).orElse(null),
                aPago(reembolso, detalle.asegurado()));
    }

    private static LiquidacionResponse aLiquidacion(Liquidacion liquidacion) {
        return new LiquidacionResponse(liquidacion.valorReconocido(), liquidacion.deducibleAplicado(),
                liquidacion.coaseguro(), liquidacion.valorAPagar());
    }

    private static PagoResponse aPago(Reembolso reembolso, Asegurado asegurado) {
        String referencia = reembolso.requierePago() ? reembolso.referenciaCliente() : null;
        return new PagoResponse(referencia, reembolso.pago().idTransferencia().orElse(null),
                asegurado.cuenta().enmascarado(), asegurado.cuenta().tipo(),
                reembolso.pago().motivoRechazo().orElse(null));
    }
}
