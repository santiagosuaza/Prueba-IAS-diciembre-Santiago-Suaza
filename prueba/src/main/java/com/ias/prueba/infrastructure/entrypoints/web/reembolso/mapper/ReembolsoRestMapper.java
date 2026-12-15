package com.ias.prueba.infrastructure.entrypoints.web.reembolso.mapper;

import com.ias.prueba.domain.model.comun.CodigoEnum;
import com.ias.prueba.domain.model.reembolso.Cufe;
import com.ias.prueba.domain.model.reembolso.Diagnostico;
import com.ias.prueba.domain.model.reembolso.Liquidacion;
import com.ias.prueba.domain.model.reembolso.Reembolso;
import com.ias.prueba.domain.model.reembolso.SolicitudRadicacion;
import com.ias.prueba.infrastructure.entrypoints.web.reembolso.dto.in.RadicarReembolsoRequest;
import com.ias.prueba.infrastructure.entrypoints.web.reembolso.dto.out.ReembolsoResponse;
import java.util.Optional;

/** Request → dominio y dominio → Response, sin lógica de negocio (ADR-002). */
public final class ReembolsoRestMapper {

    private ReembolsoRestMapper() {
    }

    public static SolicitudRadicacion aSolicitud(RadicarReembolsoRequest request) {
        return new SolicitudRadicacion(request.asegurado(), Cufe.de(request.cufe()), request.nitPrestador(),
                request.cups(), request.cantidad(), new Diagnostico(request.diagnostico()), request.fechaServicio(),
                request.fechaFactura(), request.valorPagado());
    }

    public static ReembolsoResponse aResponse(Reembolso reembolso) {
        Optional<Liquidacion> liquidacion = reembolso.liquidacion();
        return new ReembolsoResponse(reembolso.codigo(), CodigoEnum.codigo(reembolso.decision()),
                reembolso.motivo(),
                liquidacion.map(Liquidacion::valorReconocido).orElse(null),
                liquidacion.map(Liquidacion::deducibleAplicado).orElse(null),
                liquidacion.map(Liquidacion::coaseguro).orElse(null),
                liquidacion.map(Liquidacion::valorAPagar).orElse(null),
                CodigoEnum.codigo(reembolso.estado()));
    }
}
