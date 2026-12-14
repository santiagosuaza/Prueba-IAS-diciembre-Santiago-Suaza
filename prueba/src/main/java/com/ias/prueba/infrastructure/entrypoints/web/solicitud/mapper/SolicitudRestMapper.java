package com.ias.prueba.infrastructure.entrypoints.web.solicitud.mapper;

import com.ias.prueba.application.usecase.solicitud.RadicarSolicitudComando;
import com.ias.prueba.domain.model.asociado.Contacto;
import com.ias.prueba.domain.model.asociado.DatosLaborales;
import com.ias.prueba.domain.model.asociado.DocumentoIdentidad;
import com.ias.prueba.domain.model.asociado.TipoContrato;
import com.ias.prueba.domain.model.asociado.TipoDocumento;
import com.ias.prueba.domain.model.libranza.Advertencia;
import com.ias.prueba.domain.model.libranza.Oferta;
import com.ias.prueba.domain.model.seguro.Seguro;
import com.ias.prueba.domain.model.solicitud.Solicitud;
import com.ias.prueba.infrastructure.entrypoints.web.solicitud.dto.in.AsociadoRequest;
import com.ias.prueba.infrastructure.entrypoints.web.solicitud.dto.in.RadicarSolicitudRequest;
import com.ias.prueba.infrastructure.entrypoints.web.solicitud.dto.out.SolicitudRadicadaResponse;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Request → comando y dominio → Response. Solo copia y convierte campos; sin reglas de negocio. */
public final class SolicitudRestMapper {

    private SolicitudRestMapper() {
    }

    /** Los textos de enums ya vienen validados por @Pattern en el DTO. */
    public static RadicarSolicitudComando aComando(RadicarSolicitudRequest request) {
        AsociadoRequest asociado = request.asociado();
        return new RadicarSolicitudComando(
                new DocumentoIdentidad(TipoDocumento.valueOf(asociado.tipoDocumento()), asociado.documento()),
                asociado.nombres(),
                new Contacto(asociado.celular(), asociado.correo()),
                aDatosLaborales(asociado),
                request.monto(),
                request.plazoMeses());
    }

    public static SolicitudRadicadaResponse aRadicadaResponse(Solicitud solicitud) {
        Oferta oferta = solicitud.oferta();
        return new SolicitudRadicadaResponse(
                solicitud.id().valor(),
                solicitud.asociado().id().valor(),
                oferta.segmento().name(),
                oferta.tasaMensual(),
                oferta.cuotaCapitalInteres(),
                aSeguros(oferta.seguros()),
                oferta.cuotaTotal(),
                oferta.totalAPagar(),
                oferta.compromiso(),
                aAdvertencias(oferta.advertencias()),
                solicitud.vence());
    }

    private static DatosLaborales aDatosLaborales(AsociadoRequest asociado) {
        return new DatosLaborales(asociado.pagadoraId(), asociado.fechaIngreso(),
                TipoContrato.valueOf(asociado.tipoContrato()), asociado.salarioNeto(), asociado.descuentosVigentes());
    }

    /** [VIDA_DEUDOR 7000] → {"VIDA_DEUDOR": 7000}, en el orden de cálculo. */
    static Map<String, Long> aSeguros(List<Seguro> seguros) {
        return seguros.stream().collect(Collectors.toMap(
                seguro -> seguro.tipo().name(), Seguro::valor, Long::sum, LinkedHashMap::new));
    }

    static List<String> aAdvertencias(List<Advertencia> advertencias) {
        return advertencias.stream().map(Advertencia::name).toList();
    }
}
