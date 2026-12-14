package com.ias.prueba.infrastructure.entrypoints.web.solicitud.mapper;

import com.ias.prueba.application.usecase.solicitud.SolicitudConsultada;
import com.ias.prueba.domain.model.asociado.Asociado;
import com.ias.prueba.domain.model.asociado.DatosLaborales;
import com.ias.prueba.domain.model.libranza.Oferta;
import com.ias.prueba.domain.model.solicitud.Solicitud;
import com.ias.prueba.infrastructure.entrypoints.web.solicitud.dto.out.AsociadoResponse;
import com.ias.prueba.infrastructure.entrypoints.web.solicitud.dto.out.SolicitudResponse;

/**
 * Dominio → respuesta de GET /solicitudes/{id}. Solo copia campos; el enmascarado (RN-13) y el estado (RN-10) los
 * calcula el dominio. Separado de SolicitudRestMapper para mantener cada mapper pequeño.
 */
public final class ConsultaSolicitudRestMapper {

    private ConsultaSolicitudRestMapper() {
    }

    public static SolicitudResponse aResponse(SolicitudConsultada consultada) {
        Solicitud solicitud = consultada.solicitud();
        Oferta oferta = solicitud.oferta();
        return new SolicitudResponse(
                solicitud.id().valor(),
                consultada.estado().name(),
                solicitud.analista().agencia(),
                solicitud.analista().usuario(),
                consultada.radicadaLocal(),
                solicitud.vence(),
                solicitud.monto(),
                solicitud.plazoMeses(),
                oferta.segmento().name(),
                oferta.tasaMensual(),
                oferta.cuotaCapitalInteres(),
                SolicitudRestMapper.aSeguros(oferta.seguros()),
                oferta.cuotaTotal(),
                oferta.totalAPagar(),
                oferta.compromiso(),
                SolicitudRestMapper.aAdvertencias(oferta.advertencias()),
                aAsociadoResponse(solicitud.asociado()));
    }

    /** El celular sin dato sale como null (S-11). */
    private static AsociadoResponse aAsociadoResponse(Asociado asociado) {
        DatosLaborales datos = asociado.datosLaborales();
        return new AsociadoResponse(
                asociado.id().valor(),
                asociado.documento().tipo().name(),
                asociado.documento().enmascarado(),
                asociado.nombres(),
                asociado.contacto().celularEnmascarado().orElse(null),
                asociado.contacto().correo(),
                datos.pagadoraId(),
                datos.fechaIngreso(),
                datos.tipoContrato().name(),
                datos.salarioNeto(),
                datos.descuentosVigentes());
    }
}
